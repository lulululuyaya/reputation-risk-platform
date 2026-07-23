# Demo Fast Track M5 + M6 报告

## 已实现闭环

以 `EVT-0215NY607ZWV6` 为稳定事件，页面可读取正式事件及 `PRIMARY_CONTENT` 成员，并完成：人工复核、风险确认或修改、部门建议、人工确认路由、创建工单、接单、开始处理、提交反馈、完成工单、进入观察、关闭、重开与操作时间线展示。

无正式 `event_risk_assessment` 时接口返回 `PROVISIONAL_EVENT_SUMMARY`，页面明确标记为工程验证结果，不伪装为 M4 正式质量验收。

## 数据与 API

`V9009__create_demo_workflow_tables.sql` 追加 `event_demo_state`、`event_manual_review`、`routing_record`、`work_order`、`handling_feedback`、`observation_record`、`event_operation_log` 和 Demo 路由配置表。操作记录均使用 Snowflake 内部主键与公开编号；不会读取 `mock_ground_truth`。

提供：事件复核、路由推荐/确认、事件工单、工单状态动作、观察/关闭/重开和时间线 API，全部位于 `/api/v1` 且事件路径使用 `EVT-*`、工单路径使用 `WO-*`。

## Demo 配置与简化

本轮提供的业务分类→部门资料被写为受数据库约束的 `DEMO_BASELINE` 配置；稳定事件默认使用 `REPAYMENT_POLICY_DISPUTE`，但不会写回 `public_opinion_event.issue_code`。当前操作人来自 `X-Demo-Operator` 或固定 Demo 值；未接入 JWT/RBAC、SLA、通知、复杂审批和并发版本锁。模型成功/降级质量与风险数据仍属工程验证，需要后续严格验收。

## 本地验证快照（2026-07-22）

- `reputation_risk_dev` 已成功应用 V9008、V9009；未清表、未重导 V2。
- 稳定事件已实际走通复核、路由、工单、观察、关闭、重开路径；最终工作流状态为 `REVIEW`。
- 最新路由为 `REPAYMENT_POLICY_DISPUTE → TRADING_ASSET_RISK`。重复路由确认均为追加审计，不覆盖历史记录。
- 稳定事件相关验证包含 1 条复核、1 条工单、1 条处理反馈、3 条观察记录和完整操作日志；开发库当前保留 4 条追加式路由记录、15 条操作日志，便于演示时间线与审计历史。
- 后端完整测试与前端构建通过。Demo 包和前端工作流代码的 Ground Truth 禁止词扫描为 0。
