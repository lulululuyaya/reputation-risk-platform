# M7-C 处置建议 Agent MVP

## 定位与安全边界

M7-C 是独立的处置建议 Agent，不属于招小喵聊天模块。它只生成可审计的结构化处置计划草稿；不会创建、接单或完成工单，不会修改风险和路由，不会联系客户或自动对外发布。

## 输入、Prompt 与输出

- Agent：`handling-recommendation-agent-v1`
- Prompt：`handling-recommendation-prompt-v1`
- Schema：`handling-recommendation-schema-v1`
- 输入由事件、M4 风险（缺失时工程验证风险）、人工复核、已确认路由、工单状态、PRIMARY_CONTENT 摘要及现有 `POST /api/v1/knowledge/search` 组成。
- Prompt 与响应只包含公共业务编号；不读取 Ground Truth 或 Snowflake 内部 ID。

输出包括紧急程度、人工确认标记、建议动作、CASE/SOP 引用、观察方案、限制和可选“待人工审核”回复草稿。

## 校验与降级

模型输出会校验动作顺序、时限、部门白名单、启用部门及禁止操作。HIGH/CRITICAL 必须人工复核。模型、网络、JSON 或业务校验失败时，使用 `FALLBACK_TEMPLATE`，并设置 `provisional=true`；知识检索降级同样会标记工程验证状态。

## 持久化与 API

`V9013__create_event_handling_recommendation.sql` 新增追加式建议、采用记录和 `handling_plan_draft` 表。唯一键为 `event_id + agent_key + input_fingerprint`；同输入返回已有建议，输入变化追加新版本。

- `POST /api/v1/events/{eventId}/handling-recommendations/generate`
- `GET /api/v1/events/{eventId}/handling-recommendations/latest`
- `GET /api/v1/events/{eventId}/handling-recommendations`
- `GET /api/v1/handling-recommendations/{recommendationId}`
- `POST /api/v1/handling-recommendations/{recommendationId}/adopt`
- `POST /api/v1/handling-recommendations/{recommendationId}/reject`

采用操作只产生 `PLAN-*` 草稿，并写入事件操作时间线。

## 稳定 Demo 验证

在 `EVT-0215NY607ZWV6` 上，已生成：

- 建议：`HRA-0211E1QPC0000`
- 模式：`FALLBACK_TEMPLATE`
- 检索：`MYSQL_FILTER_KEYWORD`
- 知识：`CASE-021127MAC0000`、`SOP-02112AHCR0000`
- 动作：事实核验、主责部门处置方案、持续观察。
- 采用动作 1、2 后生成草稿：`PLAN-0211E420W0000`。

这组结果为工程验证和人工草稿，不是正式银行处置政策。

## 已知限制与后续演进

- 本轮模型调用复用现有 `ModelGateway`，默认关闭，实库验证走安全模板降级。
- 后续可拆分为事实核验、处置计划、口径草稿与观察评估 Agent；共享同一受控上下文和建议审计记录。
- 建议补充隔离 MySQL 测试、模型 JSON fixture 测试和正式工单“导入草稿后人工创建”表单。
