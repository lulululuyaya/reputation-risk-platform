# M7-B Spring AI 向量检索增强 MVP

## 基线与边界

- Spring Boot `3.4.5`、Java `21`，通过 Spring AI BOM `1.0.9` 接入；不升级 Spring Boot。
- Spring AI 仅用于 `EmbeddingModel` 与 `VectorStore`。M2 的 `HttpModelGateway` 和聊天/assistant 模块未改动。
- MySQL 中已审核、已发布的 CASE/SOP 仍是唯一业务事实源；向量索引只是可重建的检索派生物。
- 默认使用独立 Chroma `1.0.0` 保存可重建向量索引；`SimpleVectorStore` 仅保留为本地回滚选项，两者均明确为非生产实现。

## 配置与启动

启用真实 OpenAI-compatible embedding 时使用 `local,rag` profile，并在运行环境提供：

```bash
SPRING_PROFILES_ACTIVE=local,rag \
RAG_ENABLED=true \
RAG_VECTOR_STORE_TYPE=chroma \
CHROMA_BASE_URL=http://localhost:8000 \
CHROMA_COLLECTION_NAME=reputation_risk_knowledge_v1 \
SPRING_AI_MODEL_EMBEDDING=openai \
EMBEDDING_BASE_URL='https://provider.example/compatible-mode' \
EMBEDDING_API_KEY='***' \
EMBEDDING_MODEL='your-embedding-model' \
EMBEDDING_DIMENSIONS=1536 \
./mvnw spring-boot:run
```

先执行 `docker compose -f docker-compose.chroma.yml up -d` 并用 `curl http://localhost:8000/api/v2/heartbeat` 检查 Chroma。Chroma 模式由服务端数据卷持久化，不读写 Simple JSON。`RAG_STORE_DIRECTORY` 仅供 `RAG_VECTOR_STORE_TYPE=simple` 回滚模式使用。缺失 embedding 配置、模型故障或 Chroma 不可用时，服务仍启动，`POST /api/v1/knowledge/search` 自动返回原有 `MYSQL_FILTER_KEYWORD / RULE_BASED` 结果并标记 `fallbackUsed=true`。

当前集合按 `EMBEDDING_MODEL` 和 `EMBEDDING_DIMENSIONS` 对应的向量维度建立。更换模型、维度、chunk 或 metadata 结构时必须切换新版本集合名，例如 `reputation_risk_knowledge_v2`，不得在同一集合混写不同维度。

## 文档、元数据与审计

- CASE：总览、背景/争议、风险、处置、结果、经验六类 chunk。
- SOP：总览、适用/排除条件和每个步骤一个 chunk。
- 元数据只保存 CASE/SOP/版本等公共编号与业务字段，禁止 Snowflake 内部 ID、Ground Truth 和未发布候选。
- `V9012__create_knowledge_vector_index.sql` 新增 `knowledge_vector_index`，记录指纹、文档、模型、Store、状态和错误；完整向量不写入 MySQL。
- 相同 document + Store + 指纹会跳过重复 embedding；重建后 SimpleVectorStore 受控保存 JSON。

## 检索与接口兼容

`POST /api/v1/knowledge/search` 保持现有请求和 `cases` / `sops` 分组，追加 `vectorScore`、`ruleScore`、`finalScore`、`matchedChunks`、`embeddingModel`、`vectorStoreType`、`fallbackUsed`。

正常状态为 `HYBRID_VECTOR_MYSQL / HYBRID`：同一知识的多个 chunk 合并，最高语义分数与 MySQL 规则分按可配置的 `0.65 / 0.35` 融合。CASE 发布状态和 SOP 发布/有效期仍是硬过滤。新增：

- `POST /api/v1/knowledge/vector-index/rebuild`
- `GET /api/v1/knowledge/vector-index/status`

## Demo 验证步骤

1. 发布 CASE 和当前有效 SOP。
2. 使用上面的 embedding 配置启动后端，访问知识检索页并点击“重建向量索引”。
3. 查询“分期手续费争议怎么处理”，检查 `CASE-021127MAC0000`、`SOP-02112AHCR0000` 的分块、语义/规则/最终分数。
4. 打开 `EVT-0215NY607ZWV6`，知识辅助区应显示同一检索模式与分数标签。
5. 关闭 `RAG_ENABLED` 或移除 embedding 配置，重试检索；应显示规则降级而非整体失败。

## 已知限制与下一步

- 默认存储已迁移到 Chroma，SimpleVectorStore 仅用于显式回滚；两者继续通过同一 `VectorStore` 抽象接入业务检索层。
- 真实 Provider 的向量维度、限流与费用需在部署环境实测；仓库不保存 API Key 或运行时索引文件。
- 发布后的增量索引目前采用受控重建入口；下一步可在发布事务提交后触发按 CASE/SOP 的增量同步。
