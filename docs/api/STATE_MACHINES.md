# API 状态机与交互约束

本文件是 [`openapi.yaml`](openapi.yaml) 的业务状态补充。它只定义接口契约及其约束，不要求或暗示本轮创建数据库表、后端状态机或前端页面。

## 全局约定

- `event.statusCode`、`workOrder.statusCode` 和 `secondaryAlert.statusCode` 是相互独立的状态域，禁止用其中任一状态推断另两个状态。
- 当前风险与潜在风险必须分别读取 `riskAssessments.*.currentRisk` 和 `riskAssessments.*.potentialRisk`，不能互相覆盖，也不能从事件状态反推。
- `machineAssessment` 是可追溯的系统研判，`humanAssessment` 是人工复核意见，`finalAssessment` 是由人工复核形成的最终业务裁决。三者均不是 Ground Truth；Ground Truth 不出现在本 API 的请求或响应中。
- 每个可操作资源返回 `allowedActions`。客户端必须以当前响应里的 `enabled` 为准；隐藏或禁用按钮不能代替服务端鉴权与状态校验。
- 所有会改变资源的请求带 `expectedVersion`。版本过期返回 `409` 与 `VERSION_CONFLICT`，服务端不静默覆盖。
- 所有时间均为 RFC 3339、毫秒、带时区的字符串；所有 code 为全大写稳定枚举值。
- 风险等级固定为 `LOW`、`MEDIUM`、`HIGH`、`CRITICAL`。当前分数边界属于 `DEMO_BASELINE`，后续只能新建并发布 `BUSINESS_CONFIRMED` 规则版本，不得就地覆盖历史或 Demo 版本。

## 事件状态机

事件是内容聚合、评分、路由和观察的业务单元。工单完成不等于事件关闭；事件关闭也不会回写或伪造工单完成。

```mermaid
stateDiagram-v2
  [*] --> NEW
  NEW --> ANALYZED: 机器研判成功
  NEW --> REVIEW: 机器失败/人工门控
  ANALYZED --> REVIEW: 需要人工复核
  REVIEW --> ANALYZED: 复核完成
  REVIEW --> NEW: 要求重新研判
  ANALYZED --> ROUTED: 路由确认
  ROUTED --> PROCESSING: 至少一张工单开始处理
  PROCESSING --> OBSERVING: 所有必需工单完成
  OBSERVING --> CLOSED: 观察期通过且确认结案
  OBSERVING --> REOPENED: 二次预警/重新研判升级
  CLOSED --> REOPENED: 新增有效风险信号
  REOPENED --> ANALYZED: 重新研判完成
```

| 起始状态 | 触发/API | 目标状态 | 守卫条件 | 结果 |
|---|---|---|---|---|
| `NEW` | `POST /events/{eventId}/analysis-jobs` 后作业成功 | `ANALYZED` | 分析输出通过结构化及业务校验 | 写入新的 `machineAssessment`；不直接写最终评分。 |
| `NEW` | 作业失败、低置信度或策略要求人工介入 | `REVIEW` | 无 | 记录安全失败摘要；不以失败结果充当评分。 |
| `ANALYZED` | 策略判定需复核 | `REVIEW` | 当前/潜在风险任一非 `LOW`、置信度未达标或存在敏感条件 | `machineAssessment.manualReviewSuggested=true` 时至少应提供 `SUBMIT_REVIEW`。 |
| `REVIEW` | `POST /events/{eventId}/reviews`，决策为确认或调整 | `ANALYZED` | `expectedVersion` 一致、有复核理由和权限 | 写入 `humanAssessment` 与 `finalAssessment`，随后才能确认路由。 |
| `REVIEW` | `POST /events/{eventId}/reviews`，决策为退回重分析 | `NEW` | 有退回理由 | 保留所有旧版本，等待新分析作业。 |
| `ANALYZED` | `POST /events/{eventId}/routing-decisions` | `ROUTED` | 仅当 currentRisk=`LOW`、potentialRisk=`LOW`、置信度达标且无敏感条件时可绕过复核；其他情形必须已有 `finalAssessment` | 路由取自受控主数据与规则；人工调整必须有理由。 |
| `ROUTED` | `POST /work-orders/{workOrderId}/start` | `PROCESSING` | 工单属于该事件且已接受 | 事件可有多张工单，任一必需工单开始即可进入处理中。 |
| `PROCESSING` | 最后一张必需工单通过反馈完成 | `OBSERVING` | 无必需工单处于 `DRAFT`、`ASSIGNED`、`ACCEPTED`、`IN_PROGRESS` 或 `REJECTED` | 进入观察不改变最终评分；观察起点和周期可由生效阈值规则集确定。 |
| `OBSERVING` | `POST /events/{eventId}/close-decisions` | `CLOSED` | 观察期结束、无未解决二次预警、无未结工单、提交关闭证据 | 关闭理由与证据可审计。 |
| `OBSERVING` / `CLOSED` | 有效二次预警或重新研判信号 | `REOPENED` | 信号具备证据引用且通过权限/规则检查 | 不能把预警本身当作最终评分。 |
| `REOPENED` | `POST /events/{eventId}/reassessments` 后作业成功 | `ANALYZED` | 输出校验通过 | 新的机器评分与历史版本并存。 |

`allowedActions` 的最低行为约束：

- `NEW`：`START_ANALYSIS` 可用；其他事件写操作默认不可用。
- `REVIEW`：`SUBMIT_REVIEW` 可用；无效的路由与关闭操作必须返回 `STATE_TRANSITION_NOT_ALLOWED`。
- `ANALYZED`：根据复核门控，`SUBMIT_REVIEW` 或 `CONFIRM_ROUTING` 可用；二者不应在策略禁止时同时误启用。
- `ROUTED`：`CREATE_WORK_ORDER` 可用；`CLOSE_EVENT` 不可用。
- `PROCESSING`：`START_REASSESSMENT`、`CREATE_SECONDARY_ALERT` 可用；`CLOSE_EVENT` 不可用。
- `OBSERVING`：满足关闭守卫时才启用 `CLOSE_EVENT`。
- `CLOSED`：正常处置动作不可用；新风险信号只会经重新研判/二次预警将其重开。

即使符合低风险绕过条件，系统也绝不自动公开回复或自动结案；公开回复仍属于人工审批事项，结案仍必须经过 `OBSERVING` 的关闭守卫。

## 工单状态机

工单是事件的执行任务，工单驳回不意味着事件已处理或已关闭。V1 的 `POST /events/{eventId}/work-orders` 以已指定的责任部门直接创建 `ASSIGNED` 工单；`DRAFT` 为未来计划编排/人工保存预留，当前不提供独立草稿接口。

```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> ASSIGNED: 分派
  ASSIGNED --> ACCEPTED: 接受工单
  ASSIGNED --> REJECTED: 驳回
  ACCEPTED --> IN_PROGRESS: 开始处理
  IN_PROGRESS --> COMPLETED: 提交处理反馈
  ACCEPTED --> REROUTED: 重路由获批
  IN_PROGRESS --> REROUTED: 重路由获批
  REROUTED --> [*]
  DRAFT --> CANCELLED: 取消
  ASSIGNED --> CANCELLED: 取消
  ACCEPTED --> CANCELLED: 取消
  IN_PROGRESS --> CANCELLED: 取消
```

| 起始状态 | 触发/API | 目标状态 | 必填条件 |
|---|---|---|---|
| `ASSIGNED` | `POST /work-orders/{workOrderId}/acceptance` | `ACCEPTED` | `expectedVersion`，当前部门处理权限。 |
| `ACCEPTED` | `POST /work-orders/{workOrderId}/start` | `IN_PROGRESS` | `expectedVersion`。 |
| `IN_PROGRESS` | `POST /work-orders/{workOrderId}/feedback` | `COMPLETED` | 核查结果、处理措施、完成时间及 `expectedVersion`。 |
| `ASSIGNED` | `POST /work-orders/{workOrderId}/rejections` | `REJECTED` | 仅接单部门可驳回路由；必须给出原因 code、文本理由及 `expectedVersion`。 |
| `ACCEPTED` / `IN_PROGRESS` | `POST /work-orders/{workOrderId}/rerouting-requests` | 不变 | 只能申请重路由，不能直接驳回；申请有理由和版本号。 |
| `ACCEPTED` / `IN_PROGRESS` | `POST /work-orders/{workOrderId}/rerouting-decisions` | `REROUTED` | 仅 `OPINION_ANALYST` 或 `RISK_REVIEWER` 可批准；批准后创建新的 `ASSIGNED` 后继工单。拒绝申请则工单状态不变。 |
| `DRAFT` / `ASSIGNED` / `ACCEPTED` / `IN_PROGRESS` | `POST /work-orders/{workOrderId}/cancellations` | `CANCELLED` | 仅 `DUPLICATE`、`FALSE_POSITIVE`、`EVENT_MERGED`、`CREATED_BY_MISTAKE`；必须审计。取消不得用于重路由。 |

- `REJECTED` 的 `rejection` 必须包含 `reasonCode`、`reason` 和时间；事件应重新显示 `CONFIRM_ROUTING` 或 `CREATE_WORK_ORDER`（视策略而定），不可自动进 `OBSERVING`。
- `REROUTED` 是原工单的终态；后继工单和原工单均保留完整审计链。重路由不使用 `CANCELLED` 伪装。
- `CANCELLED` 绝不自动关闭事件；事件仍要满足事件层观察和关闭守卫。
- `COMPLETED` 的反馈是执行部门提供的事实核查/处置记录，不是事件风险已消除的证明。只有事件层的观察和关闭守卫可关闭事件。
- 超时仅更新 `slaStatusCode` 为 `OVERDUE` / `ESCALATED` 并触发提醒、标记或升级；不得自动取消、完成、改派或改变事件状态。
- 每张工单独立返回 `ACCEPT_WORK_ORDER`、`START_WORK_ORDER`、`SUBMIT_WORK_ORDER_FEEDBACK`、`REJECT_WORK_ORDER`、`REQUEST_WORK_ORDER_REROUTING`、`APPROVE_WORK_ORDER_REROUTING`、`CANCEL_WORK_ORDER` 的启用状态。

## 二次预警状态机

二次预警是一个带证据的风险信号记录。其创建不会自动改写最终评分；可触发事件重开或重新研判，但该后续结果必须经常规评分和复核流程产生。

```mermaid
stateDiagram-v2
  [*] --> NEW
  NEW --> ACKNOWLEDGED: 确认收到
  NEW --> RESOLVED: 直接判定重复/误报
  ACKNOWLEDGED --> RESOLVED: 风险处理或判定误报
  NEW --> EXPIRED: 超时失效
  ACKNOWLEDGED --> EXPIRED: 超时失效
```

| 起始状态 | 触发/API | 目标状态 | 约束 |
|---|---|---|---|
| `NEW` | `POST /secondary-alerts/{secondaryAlertId}/acknowledgements` | `ACKNOWLEDGED` | 有事件查看及预警处理权限。 |
| `NEW` / `ACKNOWLEDGED` | `POST /secondary-alerts/{secondaryAlertId}/resolutions` | `RESOLVED` | `resolutionCode` 为 `RISK_HANDLED`、`FALSE_POSITIVE` 或 `DUPLICATE`，且必须说明理由。 |
| `NEW` / `ACKNOWLEDGED` | 策略时限到期 | `EXPIRED` | 系统动作；仍保留审计记录。 |

## 阈值规则集状态机

阈值是版本化配置，不可就地改写已经用于历史研判的版本。生效规则必须在 API 中带 `sourceCode`，以避免将 `DEMO_BASELINE` 误作已确认的业务规则。

```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> PUBLISHED: 发布
  PUBLISHED --> EXPIRED: 被新版本替代或失效
```

| 起始状态 | 触发/API | 目标状态 | 守卫条件 |
|---|---|---|---|
| `DRAFT` | `POST /admin/risk-rule-sets/{ruleSetId}/publication` | `PUBLISHED` | 版本锁匹配、四个风险区间连续覆盖 0–100、观察时长/人工门控有效、具备发布权限。 |
| `PUBLISHED` | 新规则集发布或管理动作 | `EXPIRED` | 同一时点最多一个生效版本；本轮不定义直接失效接口。 |

## P0 身份、权限与数据范围

P0 认证使用本地用户表和 JWT。角色决定可执行的动作，部门关系决定可见事件与工单；两者都由服务端校验，前端只按 `allowedActions` 展示或禁用按钮。

| 主体 | 数据范围 | 关键操作边界 |
|---|---|---|
| `BUSINESS_HANDLER`（部门人员） | 仅本部门为主责或协同的事件，以及关联工单 | 只能处理本部门工单；仅 `ASSIGNED` 时可驳回路由。 |
| `OPINION_ANALYST`（舆情分析员） | 全局事件、预警和工单 | 可进行全局研判、路由；可审批重路由。 |
| `RISK_REVIEWER`（风险复核员） | 依授权可见的复核事件与关联工单 | 可提交复核；可审批重路由。 |
| `MANAGER`（管理人员） | 以 `HIGH`/`CRITICAL`、超时及二次预警为重点范围 | 只在明确授予的动作上进行升级/查看，不默认取得配置管理权限。 |
| `SYSTEM_ADMIN` | 用户、角色与权限配置范围 | 管理角色绑定；不因系统管理员身份绕过业务状态机。 |

- `GET /me` 的 `dataScope` 是当前令牌的可见范围声明；列表和详情查询必须在服务端同时实施部门、角色和风险范围过滤。
- 在无权限或资源不在部门数据范围内时，服务端返回 `ACCESS_DENIED` 或按防枚举策略返回 `RESOURCE_NOT_FOUND`；`allowedActions` 不能取代此校验。
- 超时提醒、风险升级和二次预警可以改变可见的标记与通知，但不能绕过此权限模型，也不能自动执行公开回复、结案、取消、完成或改派。

## 状态与评分的禁止推断

| 不允许的推断 | 正确读取方式 |
|---|---|
| `PROCESSING` 等于高风险 | 读取三层评分中的 `currentRisk` 与 `potentialRisk`。 |
| 工单 `COMPLETED` 等于事件 `CLOSED` | 事件必须经过 `OBSERVING` 与关闭守卫。 |
| 二次预警 `RESOLVED` 等于风险等级降低 | 仅经重新研判和（如适用）人工复核才能更新评分。 |
| `machineAssessment` 等于最终评分 | 最终评分仅在 `finalAssessment` 非空时存在。 |
| mock 标签等于分析结果 | Ground Truth 仅离线评测；不得由本 API 返回或作为请求输入。 |
