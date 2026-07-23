# 太阳花·舆情洞察与处置平台当前技术报告

**生成日期：2026-07-23**  
**报告范围：当前仓库内正在采用的前后端、数据库、模拟数据、AI 研判、知识资产与本地运行方案。**  
**排除范围：历史尝试、废弃方案、已经不作为当前主线使用的临时实现与旧演示版本。**

## 1. 项目定位

本项目是面向信用卡业务场景的舆情洞察与协同处置平台，核心目标是把分散在社交媒体、投诉渠道、新闻资讯、问答社区等来源的公开舆情转化为可研判、可聚合、可路由、可处置、可沉淀的业务对象。

当前系统采用“API First + 本地真实接口 + 可控模拟数据”的方式推进：

- 前端通过统一 API 层调用后端接口，支持 `VITE_API_MODE=mock/real` 模式隔离。
- 后端基于 Spring Boot 提供正式查询、认证、事件、工单、知识资产、AI 研判等接口。
- 数据库使用 MySQL + Flyway 管理结构演进。
- 当前模拟数据基线为 `SUNFLOWER_MOCK_DATA_V3`，用于本地演示、接口联调和业务流程验证。
- 业务可见 ID 使用带类型前缀的公共编号，内部动态主键使用应用生成的 Snowflake `BIGINT`。

## 2. 当前仓库结构

```text
reputation-risk-platform/
├── backend/                 # Spring Boot 后端服务
├── frontend/                # React + Vite + TypeScript 前端
├── data/mock/               # 当前模拟数据 SUNFLOWER_MOCK_DATA_V3
├── scripts/mock_data/       # 模拟数据生成、导入、校验脚本
├── docs/api/                # OpenAPI、状态机、前后端合同
├── docs/reports/            # 当前阶段技术与验收报告
├── db/mock-migration/       # Mock Ground Truth 隔离迁移
└── reputation-risk-course/  # 辅助教学资料，不属于运行主链路
```

当前技术基线主要参考：

- `docs/api/openapi.yaml`
- `docs/api/STATE_MACHINES.md`
- `docs/api/FRONTEND_BACKEND_CONTRACT.md`
- `docs/api/M3B_EVENT_QUERY_CONTRACT.md`
- `docs/api/M4A_EVENT_RISK_ASSESSMENT_CONTRACT.md`
- `docs/api/ASSISTANT_CHAT_CONTRACT.md`
- `data/mock/manifest.properties`
- `backend/src/main/resources/db/migration/`
- `frontend/src/`

## 3. 总体架构

```text
浏览器前端
  │
  ├─ mock 模式：MSW 拦截并返回合同示例数据
  │
  └─ real 模式：Axios 调用 Spring Boot API
          │
          ├─ 本地 JWT 认证与数据范围校验
          ├─ 舆情查询 / 事件查询 / 工单流程 / 知识资产
          ├─ 内容分析、事件聚合、风险评估、部门路由
          ├─ 多智能体研判、处置建议、知识检索、AI 助手
          │
          └─ MySQL 8.x + Flyway + MyBatis
```

关键原则：

1. **OpenAPI 与合同优先**：前端 DTO、MSW、真实后端接口尽量围绕 `docs/api` 对齐。
2. **真实模式不混 Mock**：`VITE_API_MODE=real` 时不启动 MSW，不自动降级读取 Mock 数据。
3. **权限服务端兜底**：前端做基础页面权限和按钮展示，资源级权限以服务端 `403 ACCESS_DENIED` 为最终依据。
4. **Ground Truth 隔离**：`mock_ground_truth` 仅用于离线评测和数据验证，不写入 `content_analysis`，不作为正式 API 分析结果返回。
5. **不暴露内部数值主键**：API 返回 `EVT-...`、`OPN-...`、`WO-...` 等公共编号，避免浏览器数字精度和跨系统耦合问题。

## 4. 后端技术栈与模块

### 4.1 技术栈

- Java 21
- Spring Boot 3.4.5
- Maven
- MyBatis 3.0.4 Spring Boot Starter
- MySQL Connector/J
- Flyway Core + Flyway MySQL
- Spring AI 1.0.9
- Spring Boot Validation / Web / Test

### 4.2 后端模块分层

当前后端采用按业务域拆包的模块化单体结构：

| 模块 | 路径 | 当前职责 |
|---|---|---|
| 认证与权限 | `auth` | 本地用户登录、JWT、`/me`、角色与数据范围校验 |
| 舆情查询 | `opinion` | 原始舆情列表、详情、评论、平台、发布者、指标、最新分析聚合查询 |
| 内容分析 | `analysis` | 规则基线与模型内容分析，结构化校验，安全兜底 |
| 事件查询 | `event/query`、`event/api` | 事件列表、事件详情、事件关联内容查询 |
| 事件聚合 | `event/aggregation` | 基于规则的事件聚合和聚合审计 |
| 事件风险评估 | `event/risk` | 事件级风险评估、当前风险与潜在风险区分 |
| 部门路由 | `routing` | 业务问题到主责/协同部门的推荐与确认 |
| 演示工作流 | `demo/workflow`、`demo/fasttrack` | 人工复核、路由确认、工单、观察、关闭、时间线、看板 |
| 知识治理 | `demo/knowledge` | 知识候选、案例复盘、SOP、版本、来源、审核发布 |
| 处置建议 | `handling/recommendation` | AI 辅助处置建议、采纳、草稿 |
| 多智能体 | `multiagent` | 情绪、诉求、风险、综合研判等多 Agent 编排与运行观测 |
| AI 助手 | `assistant` | 面向页面上下文的对话与资源导航建议 |
| 基础字典 | `businessfoundation` | 组织、业务分类、问题分类、风险规则、路由配置读取 |
| 基础设施 | `infrastructure` | ID 生成、公共编号、配置、Flyway 辅助工具 |
| 模拟数据 | `mock` | 本地模拟数据导入、查询、校验辅助 |

## 5. 当前 API 能力

### 5.1 认证与当前用户

| 方法 | 路径 | 说明 |
|---|---|---|
| `POST` | `/api/v1/auth/login` | 本地演示账户登录，返回访问令牌 |
| `GET` | `/api/v1/auth/demo-accounts` | 查询可用于本地演示的账户列表 |
| `GET` | `/api/v1/me` | 返回当前用户、角色、数据范围、部门范围 |

当前采用本地用户表与 JWT，不使用前端私有 `personaId` 作为真实权限判断。

### 5.2 舆情查询

| 方法 | 路径 | 说明 |
|---|---|---|
| `GET` | `/api/v1/opinions` | 舆情列表，支持关键词、平台、业务分类、风险等级、事件等筛选 |
| `GET` | `/api/v1/opinions/{id}` | 舆情详情，包含正文、平台、发布者、评论、最新指标、机器研判、关联事件 |
| `GET` | `/api/v1/opinions/{id}/comments` | 舆情评论列表 |

舆情接口读取 `raw_public_opinion`、`publisher_account`、`source_platform`、`public_opinion_comment`、`metric_snapshot`、最新有效 `content_analysis`、已有事件关系和事件。

### 5.3 事件查询与事件内容

| 方法 | 路径 | 说明 |
|---|---|---|
| `GET` | `/api/v1/events` | 事件列表 |
| `GET` | `/api/v1/events/{eventId}` | 事件详情 |
| `GET` | `/api/v1/events/{eventId}/contents` | 事件关联舆情内容列表 |
| `GET` | `/api/v1/events/{eventId}/risk-assessments/latest` | 最新事件级风险评估 |
| `GET` | `/api/v1/events/{eventId}/risk-assessments` | 事件风险评估历史 |

事件详情当前区分：

- 核心舆情；
- 相关转发及讨论；
- 当前风险与潜在风险；
- 机器研判、人工复核、最终生效结果；
- 事件状态与工单状态。

### 5.4 人工复核、部门路由与工单流程

| 方法 | 路径 | 说明 |
|---|---|---|
| `GET` | `/api/v1/events/{eventId}/workflow` | 事件处置闭环总览 |
| `GET` | `/api/v1/events/{eventId}/reviews/latest` | 最新人工复核 |
| `POST` | `/api/v1/events/{eventId}/reviews` | 提交人工复核结论 |
| `POST` | `/api/v1/events/{eventId}/routing/recommend` | 生成部门建议 |
| `POST` | `/api/v1/events/{eventId}/routing/confirm` | 确认路由 |
| `GET` | `/api/v1/events/{eventId}/routing/latest` | 最新路由 |
| `POST` | `/api/v1/events/{eventId}/work-orders` | 创建工单 |
| `GET` | `/api/v1/events/{eventId}/work-orders` | 事件关联工单 |
| `GET` | `/api/v1/work-orders` | 工单队列 |
| `GET` | `/api/v1/work-orders/{workOrderId}` | 工单详情 |
| `POST` | `/api/v1/work-orders/{workOrderId}/accept` | 接单 |
| `POST` | `/api/v1/work-orders/{workOrderId}/start` | 开始处理 |
| `POST` | `/api/v1/work-orders/{workOrderId}/feedback` | 提交阶段反馈 |
| `POST` | `/api/v1/work-orders/{workOrderId}/complete` | 申请完成工单 |
| `POST` | `/api/v1/work-orders/{workOrderId}/cancellation-requests` | 发起取消申请 |
| `POST` | `/api/v1/work-orders/{workOrderId}/cancellations/{cancellationId}/confirm` | 确认取消 |
| `POST` | `/api/v1/work-orders/{workOrderId}/cancellations/{cancellationId}/reject` | 驳回取消 |

当前规则约束：

- 只有当前风险和潜在风险均为 `LOW`、置信度达标且无敏感条件时，才允许绕过人工复核；但不得自动公开回复或自动结案。
- 工单 `ASSIGNED` 可由接单部门驳回路由；`ACCEPTED` 后只能申请重路由，不能直接驳回。
- 工单取消仅适用于重复、误报、事件合并或创建错误，且取消工单不自动关闭事件。
- 超时只触发提醒、标记和升级，不自动取消、完成或改派。

### 5.5 知识资产、检索与助手

| 方法 | 路径 | 说明 |
|---|---|---|
| `GET` | `/api/v1/knowledge-candidates` | 知识候选列表 |
| `GET` | `/api/v1/knowledge-candidates/{candidateId}` | 知识候选详情 |
| `PATCH` | `/api/v1/knowledge-candidates/{candidateId}` | 编辑候选 |
| `POST` | `/api/v1/knowledge-candidates/{candidateId}/{action}` | 提交、审核、退回、归档等状态动作 |
| `POST` | `/api/v1/knowledge-candidates/{candidateId}/publish` | 发布知识 |
| `GET` | `/api/v1/cases`、`/api/v1/cases/{caseId}` | 案例复盘 |
| `GET` | `/api/v1/sops`、`/api/v1/sops/{sopId}` | SOP 中心 |
| `POST` | `/api/v1/knowledge/search` | 智能检索 |
| `POST` | `/api/v1/events/{eventId}/knowledge/search` | 事件上下文知识检索 |
| `POST` | `/api/v1/knowledge/vector-index/rebuild` | 重建知识向量索引 |
| `GET` | `/api/v1/knowledge/vector-index/status` | 知识向量索引状态 |
| `POST` | `/api/v1/assistant/chat` | 招小喵 AI 助手对话 |

知识检索当前属于 MVP：以本地知识资产为基础，结合关键词、业务字段和向量召回能力提供辅助查询。

### 5.6 多智能体与处置建议

| 方法 | 路径 | 说明 |
|---|---|---|
| `POST` | `/api/v1/events/{eventId}/multi-agent-assessments` | 触发事件多智能体研判 |
| `GET` | `/api/v1/events/{eventId}/multi-agent-assessments/latest` | 最新多智能体研判 |
| `GET` | `/api/v1/events/{eventId}/multi-agent-assessments` | 多智能体研判历史 |
| `GET` | `/api/v1/agents/overview` | 智能体运行概览 |
| `GET` | `/api/v1/agents/runs` | 智能体运行明细 |
| `POST` | `/api/v1/events/{eventId}/handling-recommendations/generate` | 生成处置建议 |
| `GET` | `/api/v1/events/{eventId}/handling-recommendations/latest` | 最新处置建议 |
| `POST` | `/api/v1/handling-recommendations/{recommendationId}/adopt` | 采纳处置建议 |
| `POST` | `/api/v1/handling-recommendations/{recommendationId}/reject` | 拒绝处置建议 |
| `GET` | `/api/v1/handling-plan-drafts/{planDraftId}` | 处置草稿详情 |

多智能体当前包括情绪分析、诉求提取、风险识别和综合研判。若模型未启用、模型服务不可用或输出未通过结构化校验，后端会使用安全模板兜底，前端应将其展示为辅助参考，不作为最终裁决。

## 6. 数据库与数据模型

### 6.1 迁移管理

当前数据库结构由 Flyway 管理，主要覆盖：

- 核心舆情、发布者、平台、评论、指标；
- 业务基础字典、组织部门、业务分类、问题分类、规则配置；
- 内容分析与模型审计字段；
- 事件聚合、事件关系、传播关系；
- 事件风险评估；
- 部门路由配置；
- 演示工作流、工单、取消申请；
- 知识候选、案例、SOP、知识索引；
- 多智能体研判与运行观测；
- 本地认证用户与权限。

### 6.2 ID 策略

当前采用两层 ID：

1. **内部主键**：动态业务表使用应用生成的 63 位 Snowflake `BIGINT`，结构为 `41 位毫秒时间 + 10 位 workerId + 12 位序列`。
2. **公共编号**：API 与前端展示使用字符串公共编号，例如：
   - 舆情：`OPN-{PLATFORM}-{Base32Snowflake}`
   - 评论：`CMT-{PLATFORM}-{Base32Snowflake}`
   - 发布者：`PUB-{PLATFORM}-{Base32Snowflake}`
   - 事件：`EVT-{Base32Snowflake}`
   - 工单：`WO-{Base32Snowflake}`

这样既避免分库分表后的自增 ID 冲突，也避免 JavaScript 对大整数的精度问题。

### 6.3 当前模拟数据基线

当前采用 `SUNFLOWER_MOCK_DATA_V3`：

| 文件 | 当前记录数 |
|---|---:|
| `source_platform.csv` | 10 |
| `source_account.csv` | 180 |
| `raw_public_opinion.csv` | 600 |
| `public_opinion_comment.csv` | 1,800 |
| `metric_snapshot.csv` | 2,385 |
| `public_opinion_event.csv` | 24 |
| `event_content_relation.csv` | 385 |
| `content_propagation_relation.csv` | 361 |
| `simulation_ground_truth.csv` | 600 |

合计核心模拟数据 6,335 条。`manifest.properties` 记录了数据版本、生成种子、Snowflake 配置、文件哈希和记录数，可用于重复导入与一致性校验。

### 6.4 Ground Truth 隔离

`simulation_ground_truth.csv` 与数据库表 `mock_ground_truth` 仅用于本地验证和模型评测，不进入：

- `content_analysis`
- 模型输入
- 正式查询 API
- 前端业务展示

业务页面应只展示模型/规则/人工/最终评估结果，不能把 Ground Truth 伪装成分析结论。

## 7. 风险、评分与状态机

### 7.1 风险等级

风险统一使用四档：

- `LOW`：低风险
- `MEDIUM`：中风险
- `HIGH`：高风险
- `CRITICAL`：重大风险

当前分数边界属于演示基线，后续正式规则版本应新增版本，不直接覆盖当前基线。

### 7.2 风险对象区分

前后端必须同时区分：

- 当前风险与潜在风险；
- 机器评分、人工评分与最终评分；
- 事件状态与工单状态；
- 风险研判与处置状态。

列表页优先展示最终当前风险、最终潜在风险和当前处置依据；详情页才完整展示机器、人工、最终三类评分对比。

### 7.3 事件状态

当前事件状态枚举：

- `NEW`
- `ANALYZED`
- `REVIEW`
- `ROUTED`
- `PROCESSING`
- `OBSERVING`
- `CLOSED`
- `REOPENED`

### 7.4 工单状态

当前工单状态枚举：

- `DRAFT`
- `ASSIGNED`
- `ACCEPTED`
- `IN_PROGRESS`
- `COMPLETED`
- `REJECTED`
- `REROUTED`
- `CANCELLED`

前端按钮依据 `allowedActions` 展示和禁用，后端最终校验状态机和权限。

## 8. AI 与模型能力

### 8.1 内容分析 Agent

内容分析 Agent 使用：

- Prompt：`backend/src/main/resources/prompts/content-analysis-agent-v1.txt`
- Schema：`backend/src/main/resources/schemas/content-analysis-agent-v1.schema.json`

输出结构包括相关性、情绪、业务分类、问题分类、当前风险、潜在风险、证据、置信度等。

### 8.2 多智能体研判

当前多智能体 Prompt：

- 情绪分析：`backend/src/main/resources/multi-agent/emotion-analysis-prompt-v1.txt`
- 诉求提取：`backend/src/main/resources/multi-agent/appeal-extraction-prompt-v1.txt`
- 风险识别：`backend/src/main/resources/multi-agent/risk-identification-prompt-v1.txt`
- 综合研判：由多智能体编排服务聚合上述结果形成

每个 Agent 输出需通过对应 JSON Schema 校验。模型调用失败、未启用或结构化校验失败时，后端使用安全模板兜底。

### 8.3 处置建议 Agent

处置建议使用：

- Prompt：`backend/src/main/resources/handling-agent/handling-recommendation-prompt-v1.txt`
- Schema：`backend/src/main/resources/handling-agent/handling-recommendation-schema-v1.json`

当前定位是“辅助生成处理建议和草稿”，不会自动创建工单、自动回复用户或自动完成处置。

### 8.4 模型配置

后端支持 OpenAI-compatible 模型服务，常用配置通过环境变量或本地配置文件注入：

- `MODEL_ENABLED`
- `MODEL_BASE_URL`
- `MODEL_PATH`
- `MODEL_NAME`
- `MODEL_API_KEY`

技术报告不记录任何真实密钥。模型是否启用由后端启动参数和环境变量决定。

## 9. 前端技术架构

### 9.1 技术栈

- React 18
- Vite 6
- TypeScript 5
- React Router 6
- Axios
- MSW
- ECharts
- Vitest

### 9.2 目录组织

```text
frontend/src/
├── api/          # Axios client、DTO、各业务 API 封装
├── auth/         # 当前用户、权限、页面策略、动作策略
├── components/   # 通用组件、错误边界、状态组件、身份与范围条
├── mocks/        # MSW handler、Mock 数据与身份
├── pages/        # 页面级组件
├── test/         # Vitest 测试
├── ui/           # 导航与展示工具
├── App.tsx       # 顶层布局、路由、侧栏、页眉
├── main.tsx      # 入口，按模式动态启动 MSW
└── styles.css    # 当前红白灰视觉体系
```

### 9.3 当前页面与路由

| 页面 | 路由 |
|---|---|
| 态势总览 | `/dashboard` |
| 舆情事件 | `/events` |
| 人工复核 | `/events?status=REVIEW` |
| 观察跟踪 | `/events?status=OBSERVING` |
| 事件详情 | `/events/:eventId` |
| 舆情详情 | `/opinions/:opinionId` |
| 工单中心 | `/work-orders` |
| 工单详情 | `/work-orders/:workOrderId` |
| 处置草稿详情 | `/handling-plan-drafts/:planDraftId` |
| 知识候选 | `/knowledge-candidates` |
| 知识候选详情 | `/knowledge-candidates/:candidateId` |
| 案例复盘 | `/cases`、`/cases/:caseId` |
| SOP 中心 | `/sops`、`/sops/:sopId` |
| 智能检索 | `/knowledge-search` |

### 9.4 当前导航信息架构

左侧导航已按四组组织：

- 舆情监测：态势总览、舆情事件、人工复核
- 协同处置：工单中心、观察跟踪
- 知识资产：知识候选、案例复盘、SOP 中心、智能检索
- 系统管理：业务分类、部门路由、规则配置、审计日志

系统管理目前是规划中入口，不绑定路由，不触发请求。

### 9.5 前端权限与动作策略

前端当前有三层控制：

1. 页面基础访问：`pagePolicy.ts`
2. 角色判断：`rolePolicy.ts`
3. 资源动作解释：`actionPolicy.ts`

`ActionButton` 不直接解释业务权限，而是通过动作策略层读取 `allowedActions`，统一处理：

- 动作是否下发；
- 是否可展示；
- 是否可执行；
- 禁用原因；
- 必填输入。

## 10. 认证、角色与数据范围

当前真实模式使用本地登录页、演示账户和 JWT。角色控制操作权限，部门范围控制可见数据。

主要角色包括：

- 舆情管理岗
- 风险复核岗
- 职能部门经办岗
- 消费者权益保护授权角色
- 品牌与公关授权角色
- 法务合规授权角色
- 管理督办岗
- 系统管理员
- 技术只读用户

关键数据范围：

- `GLOBAL`：可看全局
- `DEPARTMENT_RELATED`：可看本部门主责/协同相关事项
- `OWN_DEPARTMENT`：可看本部门事项
- `READ_ONLY`：只读范围

真实部门范围由 `/me.dataScope.departmentCodes` 表达。`CONSUMER_PROTECTION`、`BRAND_PR`、`LEGAL_COMPLIANCE` 是授权角色，不等同于组织架构部门。

## 11. Mock 与真实模式

### 11.1 Mock 模式

`VITE_API_MODE=mock` 时：

- 动态启动 MSW；
- 常驻显示演示环境标识；
- 可使用前端身份切换；
- 用 MSW 模拟列表、详情、资源级 403、状态动作、并发冲突等。

### 11.2 Real 模式

`VITE_API_MODE=real` 时：

- 不启动 MSW；
- 不读取 Mock 数据；
- 使用后端 `/auth/login` 登录；
- 使用后端 `/me`、JWT、资源级权限和真实接口响应；
- 不自动回退 Mock。

## 12. 当前业务流程

```text
原始舆情采集/导入
  ↓
内容分析：相关性、情绪、业务分类、风险、证据
  ↓
事件聚合：同类舆情归并为事件，保留核心舆情与讨论传播
  ↓
事件级风险评估：当前风险、潜在风险、风险依据
  ↓
人工复核：确认或调整风险
  ↓
部门路由：生成建议、人工确认主责与协同
  ↓
工单处置：接单、处理、反馈、申请完成、取消申请
  ↓
观察跟踪 / 关闭 / 重开
  ↓
知识沉淀：候选、审核、案例、SOP、检索
```

当前系统强调“人机协同”：模型和规则提供建议，人工复核、部门路由和处置闭环由权限、状态机和人工操作控制。

## 13. 本地运行与验证

### 13.1 后端

常用本地启动方式：

```bash
cd backend
export DB_USERNAME=reputation_risk_app
export DB_PASSWORD='本地数据库密码'
./mvnw spring-boot:run -Dspring-boot.run.profiles=local,agent-http,multi-agent,handling-recommendation,rag
```

如果只运行无数据库测试，可使用项目内 no-db profile。涉及 Flyway、导入和真实接口时必须连接 `reputation_risk_dev`，且不使用 root 用户。

### 13.2 前端

Mock 模式：

```bash
cd frontend
VITE_API_MODE=mock pnpm dev
```

真实模式：

```bash
cd frontend
VITE_API_MODE=real VITE_API_BASE_URL=http://localhost:8080/api/v1 pnpm dev
```

### 13.3 常用校验

```bash
pnpm --dir frontend test
pnpm --dir frontend build

cd backend
./mvnw test
```

模拟数据本地导入与校验使用 `scripts/mock_data/` 下的脚本，并以 `data/mock/manifest.properties` 作为记录数、哈希和版本基准。

## 14. 当前已知边界

以下不是废弃方案，而是当前主线仍处于 MVP 或待增强的边界：

1. **系统管理页面**：左侧已展示信息架构入口，但页面和接口尚未开放。
2. **模型质量与风险分布**：当前演示数据和模型输出仍需要继续校准低/中/高/重大风险分布，使演示更接近真实业务。
3. **安全模板兜底展示**：当模型服务未启用或结果校验失败时会产生安全模板输出；前端应避免将内部技术标签作为业务结论展示。
4. **向量检索**：当前知识向量检索是 MVP，适合本地演示和联调，不等同于生产级 RAG 平台。
5. **部门路由配置**：已具备路由建议与人工确认能力，但业务问题到部门的映射仍需要结合正式业务规则持续补齐。
6. **生产认证与审计**：当前是本地用户表与 JWT，生产环境仍需要接入正式身份源、审计、密钥管理和运维监控。

## 15. 技术结论

当前项目已经形成一条完整的本地真实接口业务主线：

- 数据层具备模拟数据 V3、Flyway 结构、Snowflake 内部 ID 和公共编号；
- 后端具备舆情、事件、风险、复核、路由、工单、知识、AI 助手、多智能体与处置建议能力；
- 前端具备真实/Mock 模式隔离、登录、权限、四组导航、核心页面和统一动作策略；
- Ground Truth 与业务分析结果保持隔离；
- 状态机和 allowedActions 已作为前后端协作边界。

后续最值得优先推进的是：风险判定规则与数据分布校准、部门路由映射补齐、系统管理页面开放、模型调用稳定性与观测优化、知识检索从 MVP 走向更完整的生产级能力。
