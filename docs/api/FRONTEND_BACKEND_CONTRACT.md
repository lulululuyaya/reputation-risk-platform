# 舆情查询：前端 MSW 与后端 DTO 正式合同

**状态：已冻结（M2 查询边界）**  
**规范源：** [openapi.yaml](./openapi.yaml)

本合同仅覆盖正式业务查询接口：

- `GET /api/v1/opinions`
- `GET /api/v1/opinions/{id}`

它读取既有数据，不创建事件、不聚合事件、不写入人工复核，不返回 Ground Truth。前端在 `VITE_API_MODE=mock` 时由 MSW 按此合同演示；`VITE_API_MODE=real` 只调用正式后端接口，不读取 Mock 数据。

## 1. 数据边界

| 业务数据 | 来源表 | 使用方式 |
| --- | --- | --- |
| 原始舆情 | `raw_public_opinion` | 列表摘要与详情正文、来源链接、发布时间、数据版本。 |
| 平台 | `source_platform` | `platformCode`、`platformName`、`platformNatureCode`。 |
| 发布者 | `publisher_account` | 显示名、平台账号 ID、认证、粉丝数、主页链接。发布者不存在时字段为 `null`。 |
| 评论 | `public_opinion_comment` | 仅详情的评论列表，保留父/根评论和层级。 |
| 指标 | `metric_snapshot` | 列表及详情均取最新快照；不存在快照时计数字段与 `latestMetric` 为 `null`。 |
| 机器研判 | `content_analysis` | 只取最新 `analysis_status=SUCCESS` 的有效记录；不读取 `mock_ground_truth`。 |
| 业务分类 | `business_category` | 以有效分析的 `business_category_code` 关联名称。 |
| 事件关联 | `event_content_relation`、`public_opinion_event` | 仅展示已存在关系，不执行任何聚合算法。 |

### 事件和部门的预留语义

当前 DTO 固定保留如下字段：

```json
{
  "eventId": null,
  "eventStatus": null,
  "primaryDepartmentCode": null,
  "primaryDepartmentName": null
}
```

### 公共编号与内部主键

所有接口中的资源 ID 都是字符串公共编号，绝不返回或接收数据库中的 Snowflake `BIGINT`：

- 发布者：`PUB-{PLATFORM}-{Base32Snowflake}`；舆情：`OPN-{PLATFORM}-{Base32Snowflake}`；评论：`CMT-{PLATFORM}-{Base32Snowflake}`。
- 事件使用 `EVT-{Base32Snowflake}`；分析、快照和关系记录同样采用类型前缀。
- 平台 `source_content_id`、`source_account_id`、`source_comment_id` 是来源业务键，保留原始平台语义，不能被公共编号替代。

- 当现有 `event_content_relation` 已关联事件时，接口自动返回该事件的 `eventId` 与合约内的 `eventStatus`；不需要改 DTO。
- 没有关联、或旧事件状态不属于 API First 的事件状态枚举时，`eventStatus` 为 `null`。
- 主责部门属于后续 M4 路由能力；本轮不从规则、Ground Truth 或前端猜测，因此两个部门字段为 `null`。
- M3-A 建立/完善事件关系后，查询会自动读到真实事件数据；本接口不需要重新设计。

## 2. 统一信封、分页、时间与空值

所有成功响应：

```json
{
  "code": "SUCCESS",
  "message": "OK",
  "traceId": "trc-...",
  "timestamp": "2026-07-21T10:15:30.123+08:00",
  "data": {}
}
```

列表分页固定为：

```json
{
  "items": [],
  "page": {
    "pageNo": 1,
    "pageSize": 20,
    "totalCount": 0,
    "totalPages": 0
  }
}
```

- `pageNo` 从 1 开始；`pageSize` 范围为 1 至 100；无数据时 `totalPages=0`。
- 时间一律 RFC 3339，带毫秒与 `+08:00` 时区偏移。
- 未知或没有来源的数据使用 JSON `null`；数组无项使用 `[]`；不使用空字符串或 `0` 假装存在数据。
- 不返回 `Ground Truth`、评测标签、原始模型输出或模型审计原文。

## 3. `GET /api/v1/opinions`

### 请求参数

| 参数 | 类型 | 说明 |
| --- | --- | --- |
| `pageNo` | integer | 默认 1。 |
| `pageSize` | integer | 默认 20，最大 100。 |
| `keyword` | string | 可选，匹配标题或正文。 |
| `platformCode` | string | 可选平台 code。 |
| `businessCategoryCode` | string | 可选，来自最新有效机器研判。 |
| `currentRiskLevel` | `LOW`/`MEDIUM`/`HIGH`/`CRITICAL` | 可选，来自最新有效机器研判。 |
| `potentialRiskLevel` | 同上 | 可选，来自最新有效机器研判。 |
| `analysisStatus` | `NOT_ANALYZED`/`PROCESSING`/`SUCCESS`/`FAILED` | 可选。 |
| `eventId` | string 公共编号 | 可选，筛选已有事件关联；不接受数据库数值 ID。 |
| `sort` | string | `publishedAt,desc`（默认）、`publishedAt,asc`、`followerCount,desc`、`engagement,desc`。 |

### `items[]` 字段

```json
{
  "contentId": "OPN-WEIBO-0215NY603ZW5M",
  "title": "信用卡催收争议",
  "summary": "内容摘要",
  "platformCode": "WEIBO",
  "platformName": "微博",
  "platformNatureCode": "SOCIAL_MEDIA",
  "publisherName": "用户A",
  "publisherType": "INDIVIDUAL",
  "publisherVerified": false,
  "followerCount": 12000,
  "publishedAt": "2026-07-20T10:30:00.000+08:00",
  "likeCount": 320,
  "favoriteCount": 42,
  "commentCount": 96,
  "shareCount": 18,
  "isRelevant": true,
  "businessCategoryCode": "COLLECTION",
  "businessCategoryName": "催收",
  "currentRiskLevel": "HIGH",
  "potentialRiskLevel": "HIGH",
  "analysisStatus": "SUCCESS",
  "eventId": null,
  "eventStatus": null,
  "primaryDepartmentCode": null,
  "primaryDepartmentName": null
}
```

`currentRiskLevel`、`potentialRiskLevel`、业务分类和 `isRelevant` 只来自最新有效 `content_analysis`；不存在有效分析时均为 `null`，而 `analysisStatus` 仍能说明当前是否未分析、处理中或失败。

## 4. `GET /api/v1/opinions/{id}`

详情重复列表字段，并新增。路径中的 `{id}` 也必须是 `OPN-...` 公共编号：

| 字段 | 说明 |
| --- | --- |
| `contentText` | 经过数据权限处理后的正文全文。 |
| `sourceUrl` | 原始来源链接，可为 `null`。 |
| `publisher` | 平台账号 ID、发布者信息、认证、粉丝数、主页链接；无发布者时为 `null`。 |
| `platform` | 完整平台信息。 |
| `comments` | 评论列表，保留 `parentCommentId`、`rootCommentId`、`level`。 |
| `latestMetric` | 最新指标快照；无快照为 `null`。 |
| `machineAnalysis` | 最新有效机器研判；无成功分析为 `null`。 |
| `humanReview` | 预留人工复核结构；当前没有 M4 数据源，固定为 `null`。 |
| `event` | 关联事件摘要；没有关系时为 `null`。 |
| `dataSource` | `isSimulated` 与 `dataVersion`，说明当前数据来源。 |

`machineAnalysis` 只包含可展示的结构化研判字段：关联性、情感、业务分类、问题 code、当前/潜在风险、分数、置信度、是否建议人工复核、分析来源及模型/规则版本。它不是最终裁决，更不是 Ground Truth。

## 5. 错误合同

| HTTP | code | 触发场景 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 分页、筛选或排序参数不合法。 |
| 404 | `RESOURCE_NOT_FOUND` | `id` 对应的原始舆情不存在。 |
| 401 | `AUTHENTICATION_REQUIRED` | 后续 JWT 鉴权失败。 |
| 403 | `ACCESS_DENIED` | 后续数据范围不允许读取该资源。 |
| 500 | `INTERNAL_ERROR` | 未预期服务端错误。 |

错误同样使用 `code`、`message`、`traceId`、`timestamp` 和可选 `details` 信封。当前查询实现已返回 400/404 的统一信封；JWT 和数据范围鉴权接入时必须沿用同一错误格式。

## 6. 明确不做的事项

- 不实现 M3-A 事件聚合、事件创建或事件状态流转。
- 不实现 M4 部门路由、人工复核写入或工单。
- 不返回或使用 `mock_ground_truth`。
- 不以旧的 `/api/v1/mock/*` DTO 作为正式前端 DTO；旧接口仅用于模拟数据读取和导入验收。

## 7. 前端 MSW 对齐要求

1. 按本文件的成功信封、分页、可空字段和 RFC 3339 时间返回 `/api/v1/opinions` 与 `/api/v1/opinions/{id}`。
2. 列表直接显示风险、业务类型、关联事件和部门字段，但所有为 `null` 的字段展示“暂未关联”或“暂无研判”，不自行推断。
3. 详情只在 `machineAnalysis` 非空时展示机器研判；`humanReview=null` 时展示“暂无人工复核”。
4. Mock 与真实接口均不得混入 Ground Truth。
