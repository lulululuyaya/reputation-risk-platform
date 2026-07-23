# 后端工程

阶段 B 提供 MyBatis、MySQL 8.4、Flyway 和受控的 V1 mock 数据导入能力。权威离线模拟数据流程位于仓库根目录的 `scripts/mock_data/` 与 `data/mock/`。

## 前置条件

- Java 21
- Maven 3.9+

## 常用命令

在本目录执行：

```bash
./mvnw test
./mvnw spring-boot:run
```

如 Maven Wrapper 不可用，可使用系统 Maven：

```bash
mvn test
mvn spring-boot:run
```

默认使用 `no-db` Profile，不连接 MySQL，也不执行 Flyway，因此可在没有本地数据库时运行测试和启动应用。

## 外部模型选择（OpenAI-compatible）

模型适配器只在显式使用 `agent-http` Profile 时启用。推荐在仓库根目录的本地 `.env.local` 中选择模型；该文件不会被 Spring Boot 自动加载，启动前需由 shell 或 IDE 注入。`MODEL_*` 是本地首选名称，旧的 `ANALYSIS_AGENT_HTTP_*` 仍兼容。

```dotenv
MODEL_API_KEY=仅本地保存的密钥
MODEL_ENABLED=true
MODEL_BASE_URL=https://provider.example/compatible-mode/v1
MODEL_PATH=/chat/completions
MODEL_NAME=deepseek-v4-flash
```

```bash
set -a && source ../.env.local && set +a
./mvnw spring-boot:run -Dspring-boot.run.profiles=local,agent-http
```

`MODEL_NAME` 是唯一影响请求体 `model` 字段的模型选择项；`MODEL_BASE_URL` 和 `MODEL_PATH` 共同确定兼容接口地址。Java 业务代码不应硬编码供应商或模型名。

## 本地 MySQL Profile

`local` Profile 用于已存在的本地 `reputation_risk_dev` 数据库。启动前在 shell 中安全设置 `DB_PASSWORD`；也可按需设置 `DB_URL` 和 `DB_USERNAME`。应用不会提供或提交数据库密码。

`application-local.yml` 的安全默认值是本机 `localhost:3306` 与用户名 `reputation_risk`。它会启用 Flyway，并从 `classpath:db/migration` 执行迁移。不得使用 root 账号，不得启用 `flyway.clean`，也不得指向生产数据库。

### Demo Fast Track 启动

在已存在的本地开发库中设置 `DB_USERNAME`、`DB_PASSWORD` 后运行：

```bash
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
```

这会应用追加式 `V9008`、`V9009`（若尚未应用）。前端以 `VITE_API_MODE=real` 启动后，可在 `EVT-0215NY607ZWV6` 详情页完成复核、路由、工单、观察和结案演示。操作记录写入独立 Demo 工作流表，不会更新 M2 内容分析、M3 成员关系或 M4 风险历史；演示部门配置为 `DEMO_BASELINE`。

V2 本地开发库历史上可能记录了 mock-only `V9001`、`V9007`。`local` profile 仅忽略这类“已应用但不在核心位置”的 missing migration 校验，不执行 Flyway repair，也不重放 mock migration。

### M3 第二阶段混合事件聚合

事件聚合默认仍以确定性规则为主，兼容无模型环境；Embedding 和 LLM 灰区复核均由显式开关控制。新增审计迁移 `V9018` 只追加事件内容向量缓存、语义匹配审计和离线评估摘要表，不改变现有事件、工单、观察、知识或路由链路。

默认规则模式：

```bash
EVENT_AGGREGATION_ENABLED=true \
EVENT_AGGREGATION_HYBRID_ENABLED=false \
./mvnw spring-boot:run -Dspring-boot.run.profiles=mock-local,event-aggregation
```

开启混合评分但不调用外部模型：

```bash
EVENT_AGGREGATION_ENABLED=true \
EVENT_AGGREGATION_HYBRID_ENABLED=true \
EVENT_AGGREGATION_EMBEDDING_ENABLED=false \
EVENT_AGGREGATION_LLM_REVIEW_ENABLED=false \
./mvnw spring-boot:run -Dspring-boot.run.profiles=mock-local,event-aggregation
```

如需启用 Embedding，需先配置 Spring AI Embedding 适配能力，并显式开启：

```bash
RAG_ENABLED=true \
SPRING_AI_MODEL_EMBEDDING=openai \
EMBEDDING_BASE_URL=... \
EMBEDDING_API_KEY=... \
EMBEDDING_MODEL=... \
EVENT_AGGREGATION_HYBRID_ENABLED=true \
EVENT_AGGREGATION_EMBEDDING_ENABLED=true
```

如需启用 LLM 灰区复核，需先配置 OpenAI-compatible 模型网关，并显式开启：

```bash
MODEL_ENABLED=true \
MODEL_BASE_URL=... \
MODEL_NAME=... \
MODEL_API_KEY=... \
EVENT_AGGREGATION_HYBRID_ENABLED=true \
EVENT_AGGREGATION_LLM_REVIEW_ENABLED=true
```

LLM 只处理综合评分处于灰区的候选关系；高分自动聚合、低分自动分离均不会调用模型。模型或向量服务不可用时会记录降级原因并继续规则链路，不阻塞事件创建。

离线评估只读取固定 CSV 与 Ground Truth 标签，不写入生产事件关系：

```bash
../scripts/mock_data/evaluate_event_aggregation.py
```

评估报告见 `docs/reports/M3_HYBRID_EVENT_AGGREGATION_EVALUATION_REPORT.md`。

### 本地真实模式登录

`local` Profile 会应用 `V9016`，创建仅限本地开发的用户、角色和部门范围表。前端真实模式必须先通过 `POST /api/v1/auth/login` 获取 JWT；所有 `/api/v1/*` 业务请求均需携带 `Authorization: Bearer <token>`，前端不会再发送 `personaId` 或 `X-Demo-Operator` 伪造身份。

初始本地账户覆盖九个演示部门，另提供舆情管理、风险复核、管理督办、系统管理员和技术只读账户；初始口令统一为 `Sunflower2026!`，仅用于本机开发，首次部署前必须替换。登录页会从 `/api/v1/auth/demo-accounts` 展示可选账户；服务端只返回展示信息，不返回口令、散列或令牌。

若本机首次启动在 `V9016` 期间被中断，且 Flyway 报告该迁移失败，可在确认目标仍为本机 `reputation_risk_dev` 后，用同一非 root 数据库账户执行一次受控 repair；该操作只清除失败的 Flyway 历史记录，随后重新启动会补齐本地认证表和账户。此入口只使用本地真实模式的 `DB_*` 凭据，不使用 `MOCK_DB_*`：

```bash
./mvnw -q spring-boot:run \
  -Dspring-boot.run.main-class=com.sunflower.reputationrisk.infrastructure.flyway.LocalFlywayRepairMain
```

非 `GLOBAL` 用户只能查询本部门主责工单，以及已路由为本部门主责或协同的事件；直接访问无权限事件/工单会返回 `403 ACCESS_DENIED`。操作记录由 JWT 中的登录名写入，客户端请求头不能覆盖。

数据库集成测试默认跳过。它们使用隔离 mock 数据库；需显式设置 `MOCK_DB_URL`、`MOCK_DB_USERNAME`、`MOCK_DB_PASSWORD`（如适用）和 `RUN_DATABASE_INTEGRATION_TESTS=true`。若运行 V1–V4 升级至当前版本的增量迁移测试，另设一套空库连接 `MOCK_INCREMENTAL_DB_URL`、`MOCK_INCREMENTAL_DB_USERNAME`、`MOCK_INCREMENTAL_DB_PASSWORD`；不得与主测试库或任何业务库共用。

## 受控 mock 数据导入

只允许对隔离数据库启用，且必须同时设置 `mock-local,mock-import` Profile 与 `MOCK_IMPORT_ENABLED=true`：

```bash
SPRING_PROFILES_ACTIVE=mock-local,mock-import \
MOCK_IMPORT_ENABLED=true \
MOCK_DB_URL='jdbc:mysql://localhost:3306/reputation_risk_mock?...' \
MOCK_DB_USERNAME=reputation_risk_mock \
MOCK_DB_PASSWORD='...' \
./mvnw spring-boot:run
```

`mock-local` 会执行核心 V1–V5 和 mock-local 专用 V9001 迁移；普通 `local` Profile 只执行核心迁移，既不会创建也不会读取 `mock_ground_truth`。版本 V1–V8999 为核心历史，V9000–V9999 保留给 mock/test 专用迁移。

## BIZ-2A 规则分析基线

规则分析只允许在隔离库中显式启用 `mock-local,rule-analysis` 与 `RULE_ANALYSIS_ENABLED=true` 后运行；普通应用启动不会批量分析。它读取冻结批次正文与当前已发布的 `DEMO_BASELINE_RISK` 配置，向 `content_analysis` 写入 `rule-analysis-v1` 结果；随后才由仅限 mock-local 的评估模块读取 `mock_ground_truth` 并生成 `docs/reports/RULE_ANALYSIS_V1_REPORT.md`。Demo 风险规则尚未经业务部门正式确认。

## BIZ-1 业务主数据

`/api/v1/admin/organization-units`、`/business-categories`、`/issues`、`/issues/{issueCode}/routing` 与 `/risk-rule-sets/active` 仅提供只读查询。当前 V5 保留 DATA_CONTRACT_V1 的 15 个分类，并把“还款方式”明确拆为 `REPAYMENT_POLICY_DISPUTE` 与 `REPAYMENT_CHANNEL_FAILURE`。

项目材料未提供可确认的真实组织清单和 issue—部门主责关系，因此早期 V3 的示例组织与映射在 V5 中已停用；不会被路由接口返回。`DEMO_BASELINE_RISK` 仅用于当前 Demo，尚未经过业务部门正式确认。
