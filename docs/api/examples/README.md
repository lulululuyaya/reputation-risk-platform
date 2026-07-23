# API 示例

示例均为 `openapi.yaml` 的 JSON 载荷，使用虚构、脱敏数据，仅用于说明契约。

| 文件 | 对应接口 | 说明 |
|---|---|---|
| `dashboard-overview-response.json` | `GET /dashboard/overview` | 当前风险与潜在风险分别计数。 |
| `event-detail-response.json` | `GET /events/{eventId}` | 展示机器、人工与最终评分的明确分层，以及 `allowedActions`。 |
| `review-request.json` | `POST /events/{eventId}/reviews` | 人工调整风险并给出可审计理由。 |
| `routing-decision-request.json` | `POST /events/{eventId}/routing-decisions` | 用受控部门 code 确认路由。 |
| `work-order-rejection-request.json` | `POST /work-orders/{workOrderId}/rejections` | 工单驳回不关闭事件。 |
| `work-order-rerouting-request.json` | `POST /work-orders/{workOrderId}/rerouting-requests` | 已接单工单只能申请重路由，待舆情分析员或风险复核员审批。 |
| `work-order-cancellation-request.json` | `POST /work-orders/{workOrderId}/cancellations` | 取消仅限重复、误报、事件合并或创建错误。 |
| `validation-error-response.json` | 任意写接口 | 统一错误响应示例。 |

这些文件不会包含或暗示 Ground Truth。`finalAssessment` 是人工复核后的业务裁决，不是离线标签。
