# M7-B Chroma 向量存储迁移报告

## 1. 当前代码分析

迁移前链路为 MySQL 已发布 CASE/有效 SOP → 既有业务切块 → Spring AI EmbeddingModel → SimpleVectorStore → 本地 JSON → 向量与 MySQL 规则融合。MySQL 保存正式知识、版本、审核状态和有效期；JSON 只是可重建派生索引。

索引审计表的 `vector_store_type VARCHAR(32)` 没有限制 simple/chroma 的检查约束，唯一键包含 `(document_id, vector_store_type)`，因此无需 Flyway 迁移，simple 审计不会阻止 chroma 首次重建。

## 2. 实际修改方案与修改后架构

修改后默认链路为 MySQL → 原有 KnowledgeDocumentAssembler → Spring AI EmbeddingModel → Spring AI ChromaVectorStore → 独立 Chroma 持久化 → 原有向量搜索、Java 业务过滤、知识聚合和 MySQL 混合打分。`RAG_VECTOR_STORE_TYPE=simple` 仍创建并加载原 SimpleVectorStore JSON，作为显式回滚选项。

Chroma 不保存 CASE/SOP 的发布状态或治理事实，只保存稳定 document ID、chunk 文本、向量和检索 metadata。删除 Chroma 集合后可从 MySQL 重新构建，MySQL 始终是唯一事实源。

## 3. 版本、依赖与镜像依据

- Spring Boot：3.4.5（未升级）
- Spring AI BOM：1.0.9（未升级）
- Java：21（未升级）
- 新增 Maven 依赖：`org.springframework.ai:spring-ai-chroma-store`，由 BOM 解析为 1.0.9
- Chroma 镜像：`ghcr.io/chroma-core/chroma:1.0.0`

Spring AI 1.0.9 官方 `ChromaVectorStoreIT` 使用其测试常量 `ChromaImage.DEFAULT_IMAGE`，该常量固定为 `ghcr.io/chroma-core/chroma:1.0.0`。本地 Compose 使用相同固定版本，避免使用 latest 或凭其他版本文档猜测兼容性。

## 4. 配置项和 Bean 切换

默认配置：

```text
RAG_ENABLED=false
RAG_VECTOR_STORE_TYPE=chroma
CHROMA_BASE_URL=http://localhost:8000
CHROMA_TENANT_NAME=SpringAiTenant
CHROMA_DATABASE_NAME=SpringAiDatabase
CHROMA_COLLECTION_NAME=reputation_risk_knowledge_v1
CHROMA_INITIALIZE_SCHEMA=true
CHROMA_CONNECT_TIMEOUT_MILLIS=2000
CHROMA_READ_TIMEOUT_MILLIS=5000
EMBEDDING_DIMENSIONS=1536
```

`rag.enabled=true + type=simple + EmbeddingModel` 创建 SimpleVectorStore；`type=chroma` 创建 ChromaApi 和懒初始化 ChromaVectorStore；RAG 关闭时不注册知识 VectorStore。未知类型会启动失败并明确列出 `simple, chroma`。手动配置只产生一个 VectorStore，没有启用 Chroma 自动配置 Starter。

Chroma VectorStore 使用懒初始化，使 Chroma 停机不会阻止后端进程启动；业务服务通过 ObjectProvider 安全获取统一 VectorStore。连接或初始化失败只触发 MySQL fallback，不会静默切换到 SimpleVectorStore。

## 5. JSON 与 Chroma 索引、重新索引和幂等

Simple 模式继续从 `RAG_STORE_DIRECTORY/knowledge-simple-vector-store.json` 加载并在 rebuild 后保存。Chroma 模式不加载、迁移、覆盖或删除旧 JSON，也不导出 Chroma JSON，由 Chroma 数据卷负责持久化。

首次切换 chroma 后调用既有 `POST /api/v1/knowledge/vector-index/rebuild`：服务从 MySQL 读取全部已发布 CASE/有效 SOP，按原规则重新切块、重新生成 embedding 并写入 Chroma。审计以 `vector_store_type=chroma` 独立记录。相同 documentId、fingerprint 和 store type 已成功时直接计入 skipped；不同 store type 相互独立。

稳定 document ID 仍为 `知识公共编号:版本公共编号:chunk类型:顺序`。metadata 中列表被转换为排序后的 `|` 分隔稳定字符串，避免向 Chroma 发送复杂 Java 对象；同时保留知识类型、公共编号、版本、分类、问题、风险、部门、chunk、顺序和 fingerprint。搜索层兼容该风险列表格式。

## 6. 索引状态与降级

rebuild/status 新增或明确返回 vectorStoreType、collectionName、chromaBaseUrl、embeddingModel、embeddingDimensions 和 connectionReady，且不暴露 API Key。审计统计只计算当前 store type，避免 simple/chroma 结果混合。`productionReady` 始终为 false。

Chroma Bean 初始化、网络搜索或状态访问异常时记录不含正文和密钥的告警，知识搜索返回 MySQL `MYSQL_FILTER_KEYWORD / RULE_BASED` 且 `fallbackUsed=true`。重建前先检测整体连接；不可用时返回 `available=false`，不会为每个 chunk 写入重复失败记录。处置建议和多 Agent 继续消费 MySQL fallback。

## 7. Docker Compose 与启动

```bash
docker compose -f docker-compose.chroma.yml up -d
docker compose -f docker-compose.chroma.yml ps
docker compose -f docker-compose.chroma.yml logs -f chroma
curl http://localhost:8000/api/v2/heartbeat
```

后端示例：

```bash
cd backend
SPRING_PROFILES_ACTIVE=local,rag \
RAG_ENABLED=true \
RAG_VECTOR_STORE_TYPE=chroma \
CHROMA_BASE_URL=http://localhost:8000 \
CHROMA_COLLECTION_NAME=reputation_risk_knowledge_v1 \
SPRING_AI_MODEL_EMBEDDING=openai \
EMBEDDING_BASE_URL='实际兼容接口地址' \
EMBEDDING_API_KEY='实际密钥' \
EMBEDDING_MODEL='实际Embedding模型' \
EMBEDDING_DIMENSIONS=1536 \
./mvnw spring-boot:run
```

随后依次调用 rebuild、status 和 knowledge/search。停止容器使用 `docker compose -f docker-compose.chroma.yml down`；不加 `-v` 时项目挂载目录仍保留数据。

## 8. 测试和验收结果

新增单元测试覆盖类型选择、RAG 关闭、未知类型失败、标量 metadata、稳定 ID、Chroma 审计隔离与幂等、不可用预检，以及 Simple JSON save。已有混合搜索测试覆盖向量异常回退 MySQL。

新增 `ChromaVectorStoreIntegrationTest`，仅在 `RUN_CHROMA_INTEGRATION_TEST=true` 时运行，可验证两文档写入、相似搜索、metadata 读取和重新创建客户端后的持久数据读取：

```bash
RUN_CHROMA_INTEGRATION_TEST=true CHROMA_BASE_URL=http://localhost:8000 \
./mvnw -q -Dtest=ChromaVectorStoreIntegrationTest test
```

当前环境最初未启动 Docker daemon；尝试启动 Docker Desktop 后 daemon 曾短暂就绪，但拉取固定镜像时发生 `unexpected EOF`，随后 daemon socket 退出，因此未虚构 Chroma 实际集成通过结果。Compose 静态解析通过，Maven 确认 `spring-ai-chroma-store:1.0.9` 解析成功，RAG 专项测试 16 项全部通过。标准 `./mvnw -q test` 最终执行 200 项，失败 0、错误 0、跳过 12；其中可选 Chroma 集成测试因未设置启用环境变量而跳过。前端 Vitest 13 个文件、59 项测试全部通过，TypeScript 与 Vite 生产构建通过；仅有既有的大 chunk 体积警告。

因此首次迁移、真实检索和服务重启持久化等需要真实容器的场景尚未在本机执行；代码路径和可选集成测试已就位。Chroma 不可用降级和 Simple 回滚由单元/回归测试覆盖。

## 9. 未实现能力和剩余风险

本次未修改 chunk、Top K、阈值、过滤、聚合、融合权重、Agent Prompt/Schema 或知识治理状态机；未实现 BM25、RRF、reranker、自动增量索引、报告中心 RAG 或招小喵 RAG。

剩余风险包括真实 embedding 服务限流与维度兼容尚未联调，以及 Chroma 1.0.0 容器验收受本机 Docker 不可用阻断。更换 embedding 模型或维度必须切换新版本 collection name，不能向旧集合混写不同维度。

## 10. 回滚方法

保留旧 JSON，不做转换或删除。设置 `RAG_VECTOR_STORE_TYPE=simple` 并重启后端即可恢复原 SimpleVectorStore；不会读取或回退到 Chroma。需要重新使用旧 JSON 时同时保持原 `RAG_STORE_DIRECTORY`。回滚不会修改 MySQL CASE/SOP 和知识审计事实。
