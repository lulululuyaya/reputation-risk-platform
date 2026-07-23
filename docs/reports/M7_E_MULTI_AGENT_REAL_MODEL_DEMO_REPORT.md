# M7-E：四 Agent 真实模型激活与运行观测 Demo

## 范围与状态

本轮为 M7-D 的事件级四 Agent 增加独立 OpenAI-compatible Provider 配置、MODEL/FALLBACK 运行审计、运行统计接口和前端演示入口。不会重跑 M2 正文分析、不会修改 M4 风险、路由、工单、CASE/SOP 状态机，也不会读取 Ground Truth。

数据库迁移基线为 V9012、V9013、V9014；新增 V9015 只为 `event_agent_run` 追加 `retry_count` 和 `validation_status`，不修改既有审计记录语义。

## 启用方式

使用 Spring profile `local,multi-agent`，并在本机安全环境中注入（不得提交密钥）：

```bash
export MULTI_AGENT_MODEL_ENABLED=true
export MULTI_AGENT_MODEL_NAME='你的模型名'
export MULTI_AGENT_MODEL_BASE_URL='https://provider.example/compatible-mode/v1'
export MULTI_AGENT_MODEL_API_KEY='你的密钥'
export MULTI_AGENT_MODEL_TIMEOUT=90s
export MULTI_AGENT_MODEL_MAX_RETRIES=2
export MULTI_AGENT_MODEL_TEMPERATURE=0.1
export MULTI_AGENT_MODEL_MAX_OUTPUT_TOKENS=1400
```

四项可分别覆盖全局开关：`EMOTION_AGENT_MODEL_ENABLED`、`APPEAL_AGENT_MODEL_ENABLED`、`RISK_AGENT_MODEL_ENABLED`、`HANDLING_AGENT_MODEL_ENABLED`。未设置时继承 `MULTI_AGENT_MODEL_ENABLED`；缺少 endpoint、模型名或密钥时自动使用 `FALLBACK_TEMPLATE`，应用仍可启动。

## 固定演示

事件：`EVT-0215NY607ZWV6`。历史工程验证编号为 `ORC-0211JZZZW0000` / `MAA-0211K003C0000`；知识引用为 `CASE-021127MAC0000`、`SOP-02112AHCR0000`，处置计划草稿为 `PLAN-0211K37J40000`。

事件详情可选择：

1. **真实模型重新研判**：`forceRegenerate=true`、`executionMode=MODEL_PREFERRED`，页面会二次确认成本；
2. **安全降级演示**：`forceRegenerate=true`、`executionMode=FALLBACK_ONLY`，绝不调用 Provider。

每次均新增评估和四条 Agent 运行审计，历史版本不被覆盖。真实模型输出仍经过 JSON 解析、情感/立场/风险枚举校验、启用 issueCode 白名单、CASE/SOP 有效性及既有处置建议校验。未知 issueCode 会拒绝模型结果并安全降级，不会自由生成部门。

## 可观测性

`GET /api/v1/agents/overview` 返回总量、MODEL/FALLBACK/FAILED、成功与降级率、平均/P95耗时、平均置信度、临时研判数、按 Agent 统计及最近运行。

`GET /api/v1/agents/runs` 支持 eventCode、agentKey、status、generationMode、modelName、createdFrom、createdTo、page、size 筛选；返回公共编号、版本、耗时、重试、校验状态、错误摘要、安全输入摘要和输出摘要，不返回密钥、内部 Snowflake ID 或完整敏感原文。

Dashboard 的“多Agent运行中心”和事件详情四张卡均展示 MODEL/FALLBACK、模型名、Prompt/Schema 版本、耗时、置信度、重试次数、校验状态和安全降级原因。

## 当前验收限制

本 Codex 执行环境没有注入 `MULTI_AGENT_MODEL_*` 凭据，因此未在此环境伪造 Provider 成功或填写真实 MODEL 指标。完成 V9015 迁移后，应在本机先对固定事件运行一次真实模式；若至少一个 Agent 成功，最多再选择五个固定事件扩展演示。Provider 网络、配额、限流或不合规 JSON 会按 Agent 隔离记录并继续安全降级。

## M7-E2 实机运行结果（2026-07-22）

- 数据库：`reputation_risk_dev`；连接用户：`reputation_risk_app@localhost`。
- Flyway：V9012、V9013、V9014、V9015 均为 `success=1`；应用启动日志完成 22 个迁移的校验，schema 版本为 9015。
- 启动 profile：`local,multi-agent`；端口：8080。模型名、Base URL 和密钥从本地 `.env.local` 映射为 `MULTI_AGENT_MODEL_*`，未输出或写入仓库。
- 运行前后数据库数量均为：`event_multi_agent_assessment=3`、`event_agent_run=12`。运行中心一致显示 `MODEL=0`、`FALLBACK=12`、`FAILED=0`。
- 本执行环境的真实 `MODEL_PREFERRED` HTTP 调用被运行时数据外发安全策略拒绝，原因是该调用会把事件上下文发送到未被系统认定为可信目的地的外部 Provider。因此没有新增 ORC/MAA/AGR，也没有伪造 MODEL 结果。

请在拥有该 Provider 数据外发授权的本机终端执行一次：

```bash
set -a; source ../.env.local; set +a
export DB_USERNAME='reputation_risk_app'
export DB_PASSWORD='你的本机数据库密码'
export MULTI_AGENT_MODEL_ENABLED=true
export MULTI_AGENT_MODEL_BASE_URL="$MODEL_BASE_URL"
export MULTI_AGENT_MODEL_API_KEY="$MODEL_API_KEY"
export MULTI_AGENT_MODEL_NAME="$MODEL_NAME"
export MULTI_AGENT_MODEL_TIMEOUT=60s
export MULTI_AGENT_MODEL_MAX_RETRIES=1
export EMOTION_AGENT_MODEL_ENABLED=true APPEAL_AGENT_MODEL_ENABLED=true
export RISK_AGENT_MODEL_ENABLED=true HANDLING_AGENT_MODEL_ENABLED=true
export SPRING_PROFILES_ACTIVE='local,multi-agent'
./mvnw spring-boot:run
```

随后从浏览器的稳定事件详情点击“真实模型重新研判”，或用现有 POST 接口发送 `forceRegenerate=true`、`executionMode=MODEL_PREFERRED`。完成后用 `/api/v1/agents/overview` 和 `/api/v1/agents/runs?eventCode=EVT-0215NY607ZWV6` 记录新 ORC/MAA/AGR 及每个 Agent 的结果。
