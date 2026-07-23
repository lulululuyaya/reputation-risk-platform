# M2 Content Analysis 基线

持久化标识固定为 `llm-analysis-v1`，唯一约束为 `(content_id, analysis_key)`；重跑使用 upsert，绝不覆盖 `rule-analysis-v1`。

每条 `result_json` 必须符合 `backend/src/main/resources/schemas/content-analysis-v1.schema.json`，包含：相关性、情感、立场、内容类型、主业务分类、issueCode、核心诉求、风险类型、当前/潜在内容风险、是否需处理、置信度和证据。`raw_model_output` 保留模型原始文本；`model_name`、`model_version`、`prompt_version`、`analysis_status`、`failure_reason`、`attempt_count` 与 `duration_ms` 提供执行审计。

模型 JSON/Schema/业务校验错误会在模型适配器中仅重试一次。仍不可用时持久化 `FALLBACK` 和安全失败原因；编排或写入异常则隔离为 `FAILED`，不影响该批其他正文。批处理结束会输出总数、成功、降级、失败与平均耗时。

Ground Truth 不属于 Agent 输入或写路径。`agent-analysis-evaluation` Profile 的独立 Runner 仅在所有 600 条 `llm-analysis-v1` 记录已持久化后读取 `mock_ground_truth`，并输出 `docs/reports/LLM_ANALYSIS_V1_REPORT.md`，包括相关性、情感、内容类型、业务分类、issueCode、当前风险和潜在风险指标。

`AGENT_ANALYSIS_RUN_MODE=MISSING_ONLY` 仅处理不存在 `llm-analysis-v1` 行的正文，适合外部模型额度不足时补齐未运行内容。它不重试已有 `FAILED` / `FALLBACK` 行，且可能混用模型版本；不能作为统一模型版本的最终离线基线。
