# M7-D 事件级四 Agent 研判编排 MVP

## 边界与执行顺序

四个逻辑 Agent 均以事件为单位追加运行审计：情感研判、诉求提取、风险识别、处置建议。顺序为情感 → 诉求 → 风险 → 已确认路由与已发布知识检索 → 复用 M7-C 处置建议 Agent。前三项不重新处理 600 条正文；风险 Agent 只做语义识别，不覆盖 M4 历史评分。

| Agent | Key | Prompt | Schema |
| --- | --- | --- | --- |
| 情感 | `emotion-analysis-agent-v1` | `emotion-analysis-prompt-v1` | `emotion-analysis-schema-v1` |
| 诉求 | `appeal-extraction-agent-v1` | `appeal-extraction-prompt-v1` | `appeal-extraction-schema-v1` |
| 风险 | `risk-identification-agent-v1` | `risk-identification-prompt-v1` | `risk-identification-schema-v1` |
| 处置建议 | `handling-recommendation-agent-v1` | `handling-recommendation-prompt-v1` | `handling-recommendation-schema-v1` |

每个 Agent 有单独运行状态、Prompt/Schema、模式、耗时、置信度、错误码和 JSON 输出。`MultiAgentEventContextAssembler` 只接收 `EVT-*`，上下文仅含截断成员摘要、评论摘要、M2 聚合、M4、复核、确认路由、工单、观察和已发布/有效知识；不包含内部 ID、完整敏感正文、Ground Truth、未发布候选或密钥。

## 降级、安全与置信度

默认模型关闭。每个前三 Agent 在模型、JSON 或业务校验失败时独立产出 `FALLBACK_TEMPLATE`；未知或未启用的 issueCode 返回 `null`，不会生成部门。风险 HIGH/CRITICAL、M2 Fallback、M4 缺失或知识检索降级都会要求人工确认。统一置信度按情感 20%、诉求 25%、风险 30%、处置 25% 加权，并由 M4 置信度修正。任一 Fallback 或工程风险输入使结果 `provisional=true`。

## 持久化与 API

`V9014__create_event_multi_agent_assessment.sql` 新增追加式 `event_agent_run`（`AGR-*`）与 `event_multi_agent_assessment`（`MAA-*`）。普通同输入返回已有编排；`forceRegenerate=true` 明确产生新版本。对外仅使用公共编号。

- `POST /api/v1/events/{eventId}/multi-agent-assessments`
- `GET /api/v1/events/{eventId}/multi-agent-assessments/latest`
- `GET /api/v1/events/{eventId}/multi-agent-assessments`
- `GET /api/v1/multi-agent-assessments/{assessmentId}`
- `GET /api/v1/agent-runs/{agentRunId}`

## 稳定 Demo 验证

在 `EVT-0215NY607ZWV6` 上完成：

- 编排：`ORC-0211JZZZW0000`；研判：`MAA-0211K003C0000`；
- 四个 `AGR-*` 运行均已审计，当前均为安全 `FALLBACK_TEMPLATE`；
- 处置建议：`HRA-0211K00280000`；采用动作 1、2 后生成 `PLAN-0211K37J40000`；
- 已引用 `CASE-021127MAC0000` 和 `SOP-02112AHCR0000`；
- 同输入非强制复跑后，事件维度仍为 3 条 MAA、12 条 AGR，确认未新增记录。

这些均为工程验证与人工草稿，不是正式银行风险政策或自动化处置结果。

## 前端与已知限制

事件详情新增“多Agent研判”区域，展示四张独立卡片、模式、版本、耗时、证据摘要、警告、统一摘要及 CASE/SOP 数量。现有处置建议卡继续负责选择动作并生成 PLAN 草稿。

- Dashboard 的多 Agent 汇总指标尚未加入，本轮优先保证事件详情可演示；
- 未执行真实模型 Provider；已验证全 Fallback 链路；
- 未执行隔离 MySQL 集成测试；
- 业务字典中稳定事件的 `ISSUE_05` 不在当前启用 `issue_definition` 中，诉求 Agent 按约束返回 `null` 并要求人工确认；
- 尚未进行前三 Agent 的离线质量评估或 24 事件全量编排。
