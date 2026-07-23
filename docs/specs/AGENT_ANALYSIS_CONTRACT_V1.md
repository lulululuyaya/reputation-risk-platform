# 舆情内容分析 Agent 契约 V1

版本：`content-analysis-agent-v1`。本契约只定义语义理解和风险信号提取；不写数据库、不参与路由或工单决策。

## 输入

`AnalysisAgentRequest` 包含：`sourceContentId`、`platformCode`、`publisherType`、`title`、`content`、`commentSummary`、`publishedAt`、`latestMetrics` 和 `traceId`。正文、标题和评论摘要是不可信输入，调用方必须将其与系统指令隔离。

请求中没有、也不得加入 Ground Truth、部门、路由结果、工单、事件状态或最终风险分。指标快照只提供上下文，不构成最终风险结论。

## 结构化输出

`AnalysisAgentResult` 产出相关性、受控 `contentType` 与 `sentiment`、核心诉求、一个业务分类候选、字符串 `issueCodeCandidates`、`SemanticRiskSignals`、媒体/监管/官方回应标记、人工复核建议、置信度、证据及模型/Prompt/分析版本。

`issueCodeCandidates` 只是候选列表；业务主数据合并前不校验其是否存在，更不将其作为最终 issueCode。`SemanticRiskSignals` 只表达消费者权益、法律、监管、数据安全、资金安全、疑似欺诈、营销误导、催收合规及证据可靠性，不能替代最终风险等级。

## 与规则引擎的边界

Agent 不决定最终负责部门、不执行部门路由、不计算最终风险分、不创建工单、不修改事件状态、不执行 SLA、不宣布处置完成，也不生成对外回复。后续规则引擎基于已校验的候选、语义信号、传播指标和业务主数据作出这些决定。

## Ground Truth 隔离

Ground Truth 仅用于离线评测或 mock-local 专用展示。它不得进入 `AnalysisAgentRequest`、Prompt、模型调用载荷、模型上下文或 Agent 输出，也不得写入 `content_analysis`。

## HTTP Gateway 与默认关闭

`ModelGateway` 是唯一的供应商适配边界，`AnalysisAgent` 不依赖 OpenAI-compatible 或任何特定供应商的请求/响应格式。启用 HTTP 适配后的链路固定为：

`AnalysisAgentRequest → AnalysisPromptBuilder → ModelGateway → HttpModelGateway → AnalysisAgentResponseParser → AgentOutputValidator → AnalysisAgentResult`。

HTTP 适配默认关闭（`analysis.agent.http.enabled=false`）。关闭时 Spring 只装配 `FallbackAnalysisAgent`，不创建外部 Gateway，因而普通 Profile 不会意外发起网络请求。启用后必须显式给出 `base-url`、`path`、`model` 与 `api-key-env`；缺失或非法配置会在启动时失败。API Key 仅由 `api-key-env` 指向的运行环境变量提供，不能写入 YAML、代码、日志、异常或数据库。

首版 Gateway 仅封装一种受控 OpenAI-compatible POST 信封；其请求包含系统指令和 JSON 形式的用户载荷，响应只向上游暴露模型文本与必要元数据。连接超时、读取超时和最大响应字节数均受配置控制。

## Prompt 构造与不可信输入

`AnalysisPromptBuilder` 从 `content-analysis-agent-v1.txt` 读取固定系统指令，并用 Jackson 把 `AnalysisAgentRequest` 序列化到独立的 `<untrusted_input_json>` 区块。它不通过字符串拼接把正文混入系统指令，也不接受 Ground Truth、部门映射、路由、工单、最终风险分或处置结论。格式修复重试只能追加“重新输出合法 JSON”的指令，不能补充业务答案。

## 结构化解析

`AnalysisAgentResponseParser` 只接受纯 JSON 对象，或唯一一层包裹 JSON 的 ```` ```json ```` / ```` ``` ```` 代码块。JSON 前后存在解释性业务文本、未知字段、缺失 Schema 字段、类型不匹配、非法 JSON 都会被拒绝。它使用拒绝未知字段的 Jackson 配置，并在反序列化后执行 `AgentOutputValidator`；不会猜测缺失字段、补造 Evidence、改写 issueCode 或置信度。

## 失败、重试与降级

调用方必须先解析 JSON，再执行 `AgentOutputValidator`。首版最多尝试两次：超时、临时网络错误、5xx、空响应、JSON/Schema/业务校验失败可重试一次；400、401 等 4xx、配置错误和响应超限不重试。解析失败的第二次请求仅要求重新输出合法 JSON。

两次失败或不可重试失败后，使用 `FallbackAnalysisAgent`：`confidence=0`、`manualReviewSuggested=true`、空候选和空证据，并通过 `fallbackReason` 明示安全错误类型。校验失败以 `AgentValidationResult` / `AgentOutputValidationException` 返回结构化错误，禁止静默接受。

受控错误类型为：`AGENT_DISABLED`、`CONFIGURATION_ERROR`、`NETWORK_TIMEOUT`、`NETWORK_ERROR`、`MODEL_HTTP_ERROR`、`EMPTY_RESPONSE`、`RESPONSE_TOO_LARGE`、`INVALID_JSON`、`SCHEMA_VALIDATION_FAILED`、`BUSINESS_VALIDATION_FAILED` 与 `FALLBACK_USED`。错误消息不得包含完整原文、完整供应商响应、URL 查询参数或密钥。

## 版本与可追溯性

每个结果必须记录 `modelName`、`modelVersion`、`promptVersion` 和 `analysisVersion`。V1 的 Prompt 版本固定为 `content-analysis-agent-v1`；未来存储分析记录时应连同 `traceId` 保存这些值，但本轮不持久化。

每次外部尝试只记录安全摘要：`traceId`、尝试次数、耗时、状态、错误类型、模型版本和 Prompt 版本。日志不得输出 API Key、Authorization Header、完整正文、评论摘要或完整供应商响应。真实模型接入前必须完成审批、运行环境变量注入、目标地址白名单、网络与数据出境评估，并使用显式的 `agent-http` Profile 和 `MODEL_ENABLED=true`（兼容旧变量 `ANALYSIS_AGENT_HTTP_ENABLED=true`）。本地模型选择使用 `MODEL_NAME`、`MODEL_BASE_URL` 和可选的 `MODEL_PATH`；凭据默认仍从 `MODEL_API_KEY` 读取。

## Evidence

每个非降级结果都必须含 `AgentEvidence`。`quote` 必须在声明的 `TITLE`、`CONTENT` 或 `COMMENT_SUMMARY` 输入中逐字找到；`reason` 只解释该引文支持的语义判断。无来源、无法回溯、包含部门、工单、SLA 或处置完成决定的输出会被拒绝。
