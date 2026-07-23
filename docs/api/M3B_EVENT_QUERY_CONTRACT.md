# M3-B1 正式事件查询合同

**状态：已冻结（M3-B1）**  
**规范源：** [openapi.yaml](./openapi.yaml)

本文件只冻结 M3-A `rule-event-cluster-v1` 的正式只读事件查询边界，供 M3-B2 后端实现与 M3-B3 前端适配共同使用。它不表示接口已实现，也不授权重新运行聚合、变更事件成员或读取 Ground Truth。

## 接口与分页

| 接口 | 返回 | 分页边界 |
| --- | --- | --- |
| `GET /api/v1/events` | `EventQueryPageEnvelope` | 事件分页；默认 `pageNo=1`、`pageSize=20`，最大 100。 |
| `GET /api/v1/events/{eventId}` | `EventQueryDetailEnvelope` | 单一事件详情；无成员内容的事件是数据异常，不能返回正常详情。 |
| `GET /api/v1/events/{eventId}/contents` | `EventContentPageEnvelope` | 成员内容分页；只返回 `PRIMARY_CONTENT` 关系。 |

列表可使用 `keyword`、`status`、`currentRiskLevel`、`potentialRiskLevel`、`businessCategoryCode`、`platformCode`、`publishedFrom`、`publishedTo`、`sentimentScope`、`sortBy` 和 `sortDirection`。`sentimentScope` 默认 `NEGATIVE`，可选 `ALL` 或 `POSITIVE`。排序字段、方向、默认值和非法值均以 OpenAPI 枚举为准；实现必须对并列值追加稳定的 ID 次序。

## 展示与审计边界

- `eventId` 是数据库事件主键；`eventCode` 是业务稳定事件编码。
- `aggregationRuleVersion` 显示 `rule-event-cluster-v1`；稳定 fingerprint、`aggregation_basis`、原始模型输出和执行审计 JSON 不对业务前端暴露。
- `primaryDepartment=null` 表示待路由；当前不得猜测或填入模拟部门。
- `humanReview=null` 表示尚无人工复核数据源。
- 指标不存在时为 `null`；无数组项时返回 `[]`；不得用 `0` 或空字符串伪造数据。
- `latestAnalysis` 仅可来自最新 `llm-analysis-v1`、`SUCCESS` 的结构化结果；无有效结果时为 `null`，不得回退到 Ground Truth。
- `eventSentiment` 是事件处置分类，由所有 PRIMARY_CONTENT 的有效分析汇总：LLM SUCCESS 优先，规则 SUCCESS 仅作降权兜底。只有负向或标准风险类型达到成员加权覆盖阈值的事件才为 `NEGATIVE` 并进入风险处置展示；其余事件为 `POSITIVE`（正向 / 非处置），不显示风险等级。成员原始 `sentimentCode` 仍保留其 POSITIVE、NEUTRAL、NEGATIVE 细分，热度/传播不能单独使非处置事件进入处置链路。

## Ground Truth 隔离

M3-B 正式请求、响应和 Schema 中不得出现 `groundTruth`、`expectedRisk`、`expectedCategory`、`trueLabel`、`expectedEventId` 或任何离线评估标签。B2 查询 Mapper 只能读取 M3-A 事件、关系、原始内容、发布者、平台、指标和有效 `content_analysis`；旧 `/api/v1/mock/*` DTO 不能作为正式接口数据源。

## 错误合同

所有错误均使用既有 `ErrorEnvelope`（`code`、`message`、`traceId`、`timestamp`、可选 `details`）：

| HTTP | `code` | 含义 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 分页、时间范围、筛选、排序或路径参数非法。 |
| 401 | `AUTHENTICATION_REQUIRED` | 未认证。 |
| 403 | `ACCESS_DENIED` | 无资源权限。 |
| 404 | `RESOURCE_NOT_FOUND` | 事件不存在。 |
| 409 | `VERSION_CONFLICT` | 仅为后续修改接口预留；三个只读接口当前不会主动产生此错误。 |
| 500 | `INTERNAL_ERROR` | 内部查询异常。 |

## B2 / B3 交接

**B2** 必须按 OpenAPI 的 `EventQuery*` 和 `EventContent*` Schema 实现三个接口；只读查询不得写入数据库、触发聚合或联结 `mock_ground_truth`。列表必须按事件去重，`contentCount` 与真实 `PRIMARY_CONTENT` 关系数一致；双帖事件应返回 `1060`、`1082`。

**B3** 必须让 mock/real 适配层都映射到该合同。页面不得读取环境变量或兼容两套字段；MSW 结构的对齐属于 B3，不属于本阶段。

## 本阶段未实现

- Controller、Service、Mapper、数据库查询；
- 前端或 MSW 改造；
- 部门路由、人工复核写入、工单、RAG；
- M3-A 聚合算法、Demo 清单或 Flyway 迁移。
