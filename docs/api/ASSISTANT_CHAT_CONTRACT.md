# 招小喵舆情智能助手聊天合同 V1

状态：已冻结（Demo MVP 第二阶段：真实只读工具接入）

## 边界

`POST /api/v1/assistant/chat` 是只读的事件页上下文问答入口。它只通过既有事件、风险、人工复核、路由和工单 Service 读取数据；不能修改风险、复核、路由、工单、案例或 SOP。

当前仅支持 `pageType=EVENT_DETAIL`。`resourcePublicId` 必须是现有的 `EVT-...` 公共编号，永不接受数据库内部 ID。

请求：

```json
{
  "pageType": "EVENT_DETAIL",
  "resourcePublicId": "EVT-0215NY607ZWV5",
  "question": "这个事件目前的风险和趋势是什么？"
}
```

成功响应沿用统一 `ApiSuccessResponse` 信封，`data` 合同为：

```json
{
  "answer": "……",
  "answerMode": "TEMPLATE_FALLBACK",
  "references": [
    {
      "referenceType": "EVENT",
      "resourcePublicId": "EVT-0215NY607ZWV5",
      "title": "事件标题",
      "summary": "事件摘要"
    }
  ],
  "warnings": [
    {
      "code": "TEMPLATE_FALLBACK",
      "level": "INFO",
      "message": "当前为稳定模板回答，不代表大模型判断或正式业务结论。"
    }
  ],
  "usedTools": ["get_event_context", "get_latest_risk"],
  "toolResults": [
    {
      "tool": "get_event_context",
      "success": true,
      "durationMs": 4,
      "resourcePublicId": "EVT-0215NY607ZWV5",
      "errorType": null,
      "data": {"eventPublicId": "EVT-0215NY607ZWV5", "status": "ANALYZED"}
    }
  ],
  "quickQuestions": ["这个事件目前的风险和趋势是什么？"],
  "suggestedActions": [
    {
      "actionCode": "OPEN_EVENT_DETAIL",
      "label": "查看最新风险",
      "description": "核对当前与潜在风险的正式评估记录。",
      "targetPageType": "EVENT_DETAIL",
      "resourcePublicId": "EVT-0215NY607ZWV5",
      "requiresHumanConfirmation": true
    }
  ]
}
```

## 受控工具

`usedTools` 只可能出现下列审计标识，客户端不得将它们当作可调用命令：

- `get_event_context`
- `get_event_timeline`
- `get_latest_risk`
- `get_latest_review`
- `get_latest_routing`
- `get_event_work_orders`
- `search_published_knowledge`
- `generate_case_candidate_draft`
- `generate_sop_candidate_draft`

后两个仅表示草稿准备建议：本阶段不会创建候选、不会提交审核、更不会发布。

已接入真实只读结果的工具为 `get_event_context`、`get_latest_risk`、`get_latest_review`、`get_latest_routing`、`get_event_work_orders`，以及稳定 Demo 工作流时间线的 `get_event_timeline`。每次调用均返回统一 `AssistantToolResult`，记录工具名、成功状态、耗时、资源公共编号和安全错误类型；日志不记录正文或评论。

## 回答模式与配置

- `TEMPLATE_FALLBACK`：模型未启用、不可用、超时或返回非法 JSON 时，基于真实工具结果生成。必带降级说明，不能被呈现为模型判断。
- `MODEL`：仅在已启用且已有受控 `ModelGateway` 成功返回严格 `{ "answer": "..." }` 时使用；模型只组织工具事实，不做工具路由或写操作。

环境变量映射：

- `ASSISTANT_ENABLED`（默认 `true`）：关闭时接口返回 `503 DEPENDENCY_UNAVAILABLE`。
- `ASSISTANT_MODEL_ENABLED`（默认 `false`）：为 `true` 且现有受控 `ModelGateway` 已配置时才允许模型措辞；否则安全降级。
- `ASSISTANT_KNOWLEDGE_ENABLED`（默认 `true`）：关闭时不执行知识检索并返回明确警告。

## 错误合同与权限边界

- 非法 `pageType`、空/非法 `resourcePublicId`、空问题：`400 VALIDATION_ERROR`。
- 不存在事件：`404 RESOURCE_NOT_FOUND`。
- 资源访问检查拒绝：`403 ACCESS_DENIED`。
- 助手整体关闭：`503 DEPENDENCY_UNAVAILABLE`。

当前后端尚未提供统一认证主体；助手在读取上下文前调用 `AssistantResourceAccessChecker` 扩展点。接入正式鉴权后必须在该点实现数据范围判断，不能让助手绕过各业务服务或直接访问 Mapper/数据库。

## 本地前端模式

- Mock 演示：`VITE_API_MODE=mock`（默认），MSW 会拦截 `/api/v1/*` 并返回明确的演示助手结果。
- 真实联调：`VITE_API_MODE=real`，MSW 不启动。开发期可使用 `VITE_API_PROXY_TARGET=http://localhost:8080` 通过 Vite 代理访问 Spring Boot，`VITE_API_BASE_URL` 保持 `/api/v1`。

事件详情 URL 的路由参数不是助手资源合同。前端只会在详情响应已返回合法 `EVT-*` 的 `eventId` 后调用聊天接口；数字路由参数不会作为 `resourcePublicId` 发送。
