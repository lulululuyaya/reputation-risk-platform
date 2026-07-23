# M2 工程验收报告：Content Analysis Agent 基线

## 验收快照

- 代码快照时间：2026-07-21（本地工作区）
- 数据库迁移版本：`V9002__add_llm_content_analysis_audit.sql`
- 数据版本：`SUNFLOWER_MOCK_DATA_V1`
- 分析标识：`llm-analysis-v1`
- 对照分析标识：`rule-analysis-v1`（保留，未被覆盖）
- Prompt 版本：`content-analysis-agent-v1`
- 结构化 Schema：`backend/src/main/resources/schemas/content-analysis-v1.schema.json`
- 本阶段实际模型：`qwen3.5-plus-2026-04-20`、`qwen3.6-27b`

本阶段因外部 API 配额限制发生过模型切换。因此同一 `analysis_key` 下存在模型版本混用；该结果适合工程链路验证与演示，不作为统一模型配置下的最终离线效果基线。

## 实际运行结果

`content_analysis` 中 `analysis_key = 'llm-analysis-v1'` 的记录总数为 **600**，与 600 条 `raw_public_opinion` 一一对应。

| analysis_status | 数量 | 说明 |
| --- | ---: | --- |
| `SUCCESS` | 367 | 模型输出完成 JSON 解析、Schema 与业务枚举校验，并已持久化。 |
| `FALLBACK` | 213 | 两次模型尝试后未得到可用结构化结果，已保存降级结果并标记人工复核。 |
| `FAILED` | 20 | 单条持久化/编排异常已隔离记录，不影响其他内容继续执行。 |
| 合计 | 600 | 每条正文均有分析结果或明确失败状态。 |

`FALLBACK` 原因分布：

| 失败分类 | 数量 |
| --- | ---: |
| `NETWORK_ERROR` | 139 |
| `MODEL_HTTP_ERROR` | 72 |
| `BUSINESS_VALIDATION_FAILED` | 2 |

## 已验证的工程能力

- 通过现有模型适配器调用 OpenAI Compatible 大模型，并保留规则降级路径。
- 单条内容生成结构化分析；持久化结果包含相关性、情感、立场、内容类型、业务分类、issueCode、诉求、风险、处理建议、置信度与证据。
- 模型原始输出及 `model_name`、`model_version`、`prompt_version`、`analysis_status`、`failure_reason`、`attempt_count`、`duration_ms` 已纳入审计字段。
- 对模型结构化输出执行 JSON 解析、Schema、枚举与业务规则校验；失败自动重试一次。
- 批量任务按单条隔离，个别调用/写入失败不会终止整批任务。
- `(content_id, analysis_key)` 使用唯一约束和 upsert 保证幂等；`rule-analysis-v1` 与 `llm-analysis-v1` 可并行保留。
- Ground Truth 未参与 Agent 输入或写入路径；离线评估设计为独立 Runner。

## 历史 SQL 失败说明

20 条 `FAILED` 的失败类别均为 `TransientDataAccessResourceException`。这些记录产生于早期 SQL 插入语句参数占位符数量错误（第 35 个参数对应 34 个占位符）的运行批次。

该问题随后已修复；后续单条真实模型调用已成功持久化，证明数据库迁移、审计字段和当前写入链路可用。历史失败记录保留以保持执行审计真实，不在本阶段因额度不足而全量覆盖重跑。

## 已知限制

- 139 条网络错误与 72 条 HTTP 错误发生在外部模型服务调用阶段；大量 HTTP 错误呈现为极短时间内的两次重试失败，符合配额、限流或瞬时服务异常的特征。当前历史记录未持久化 HTTP 状态码/响应体，无法仅凭数据库精确区分 429、4xx 或 5xx。
- 受模型 API 配额限制，本阶段没有在单一模型、单一配置下完成 600 条全部 `SUCCESS` 的高质量结果。
- 213 条降级记录不等同于大模型研判成功结果；用于展示时应优先选择 367 条 `SUCCESS` 中的样本。
- 当前混用两个模型版本，不应将该批结果用于严肃的模型横向比较或最终离线质量结论。
- `llm-analysis-v1` 的独立离线效果报告待在统一模型配置、完成重试策略后生成；现有历史 `agent-analysis-v1` 报告不能替代本版本报告。

## M2 验收结论

**M2 有条件工程验收通过。**

大模型研判接入、结构化校验、持久化、幂等、重试、降级和审计链路已验证。

受外部模型服务配额、限流或瞬时异常影响，本阶段未要求完成统一配置下的 600 条全量高质量分析。该限制不阻塞 M3 事件聚合及后续业务闭环开发。

## 后续补充任务

1. 在可用额度恢复后，以一个固定模型版本重跑 `llm-analysis-v1` 的 600 条正文，形成统一可比基线。
2. 在模型网关中持久化安全的 HTTP 状态码和响应摘要，区分限流、配额、鉴权和服务端异常。
3. 对历史 `FAILED` 与 `FALLBACK` 增加按状态定向重试能力，避免全量重复消耗额度。
4. 统一配置完成后运行独立离线评估，产出相关性、情感、内容类型、业务分类、issueCode、当前风险和潜在风险指标报告。
5. 演示阶段固定选择 `SUCCESS` 状态的 50 条样本，避免把降级结果误表述为大模型研判结果。
