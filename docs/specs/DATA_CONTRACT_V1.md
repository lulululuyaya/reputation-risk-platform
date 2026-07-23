# 模拟数据契约 V1

## 范围与批次

模拟数据 V1 仅包含文本正文、评论、发布者、平台、事件关系和互动指标快照，不包含图片、视频、音频、附件和 OCR 数据。所有动态 CSV 记录的 `data_version` 为可复现、可审计的批次业务编码；V1 默认值为 `SUNFLOWER_MOCK_DATA_V1`。

数据库使用通用 `ingestion_batch` 记录批次状态、数量和 manifest SHA-256；本轮不创建 `simulation_batch`，也不为既有核心表追加批次外键。`data_version` 继续保存外部批次业务码。除静态 `source_platform` 外，模拟导入的账号、正文、评论、指标、事件、事件关系、传播关系与 Ground Truth 均持有 `is_simulated + data_version`。`simulation_ground_truth.csv` 只可进入 mock-local/test 专用 `mock_ground_truth`，绝不得进入 `content_analysis` 或模型输入。

## 主键、业务键与关联

| 字段 | CSV / SQL 类型 | 所属 | 内部主键 | 来源业务键 | 模拟业务编号 | CSV 关联与导入映射 | 唯一规则 | 可空 | 示例 |
|---|---|---|---:|---:|---:|---|---|---:|---|
| `account_id` | BIGINT | 数据库 `publisher_account.id`（来源账号表） | 是 | 否 | 否 | 不出现在 V1 CSV；以 `(batch_id, platform_id, source_account_id)` 解析得到 | 数据库 PK | 否 | `101` |
| `source_account_id` | VARCHAR(128) | `source_account.csv` / `publisher_account` | 否 | 是 | 是 | 正文、评论用 `(data_version, platform_code, source_account_id)` 引用；导入后映射为 `account_id` | CSV：`data_version + platform_code + source_account_id` | 否 | `ACCOUNT-SUNFLOWER_MOCK_DATA_V1-100001` |
| `content_id` | VARCHAR(128) | 正文 CSV 及关联 CSV | 否 | 否 | 是 | 评论、快照、事件关系、传播关系、Ground Truth 均用它关联；导入后映射为 `raw_public_opinion.id` | CSV：`data_version + content_id` | 否 | `CONTENT-SUNFLOWER_MOCK_DATA_V1-200001` |
| `id`（正文） | BIGINT | 数据库 `raw_public_opinion.id` | 是 | 否 | 否 | 不出现在 CSV；由导入后的 `content_id` 解析 | 数据库 PK | 否 | `1001` |
| `source_content_id` | VARCHAR(128) | `raw_public_opinion.csv` | 否 | 是 | 否 | 平台原始正文编号；与 `content_id` 分开保留 | `data_version + platform_code + source_content_id` | 否 | `WEIBO-SUNFLOWER_MOCK_DATA_V1-200001` |
| `event_id` | BIGINT | 数据库 `public_opinion_event.id` | 是 | 否 | 否 | 不出现在 CSV；由 `event_code + batch_id` 解析 | 数据库 PK | 否 | `2001` |
| `event_code` | VARCHAR(128) | 事件、事件关系、Ground Truth | 否 | 否 | 是 | 事件关系和 Ground Truth 引用；导入后映射为 `event_id` | `data_version + event_code` | 否 | `EVT-SUNFLOWER_MOCK_DATA_V1-001` |
| `comment_id` | VARCHAR(128) | `public_opinion_comment.csv` | 否 | 否 | 是 | `parent_comment_id`、`root_comment_id` 均引用这个 CSV 业务号；导入后映射为评论表内部 `id` | `data_version + comment_id` | 否 | `COMMENT-SUNFLOWER_MOCK_DATA_V1-300001` |
| `id`（标签） | VARCHAR(128) | `simulation_ground_truth.csv` | 否 | 否 | 是 | 仅标签记录自身编号；不得用来关联正文 | `data_version + id` | 否 | `LABEL-SUNFLOWER_MOCK_DATA_V1-500001` |
| `batch_code` | VARCHAR(64) | 数据库 `ingestion_batch.batch_code` | 否 | 是 | 是 | 等于 CSV `data_version`，用于导入审计与幂等控制 | 数据库唯一 | 否 | `SUNFLOWER_MOCK_DATA_V1` |
| `data_version` | VARCHAR(64) | 全部动态 CSV / 核心模拟记录 | 否 | 是 | 是 | CSV 跨文件、审计和批次隔离；核心表保留该外部业务码 | `is_simulated + data_version` 作为安全清理条件 | 否 | `SUNFLOWER_MOCK_DATA_V1` |

`source_platform.csv` 是平台字典，正文和账号以 `platform_code` 引用。数据库仍使用 `source_platform.id` 内部外键。`snapshot_id` 与关系文件的 `relation_id` 是 CSV 记录业务号，不是数据库主键。

## 文件契约

| 文件 | 主业务键 | 关键外键 / 规则 |
|---|---|---|
| `source_platform.csv` | `platform_code` | 平台代码唯一，静态主数据不带 `data_version`。 |
| `source_account.csv` | `source_account_id` | `platform_code` 必须存在；批次内平台账号唯一。 |
| `raw_public_opinion.csv` | `content_id` | `platform_code`、`source_account_id` 必须存在；仅文本字段，不提供媒体字段。 |
| `public_opinion_comment.csv` | `comment_id` | 正文、账号必须存在；父/根评论必须存在、属于同一正文且无环。 |
| `metric_snapshot.csv` | `snapshot_id` | `content_id` 必须存在；时间严格递增且不早于正文；累计值非负且非递减。 |
| `public_opinion_event.csv` | `event_code` | 批次内唯一；关联正文至少两条。 |
| `event_content_relation.csv` | `relation_id` | `event_code`、`content_id` 必须存在；一条正文 V1 只属于一个标准答案事件。 |
| `content_propagation_relation.csv` | `relation_id` | 源/目标 `content_id` 与 `event_code` 必须存在。 |
| `simulation_ground_truth.csv` | `id`，正文关联为 `content_id` | 每条正文恰一条；聚合字段、评测标签及传播曲线标准答案。 |

## 枚举冻结

内容类型：`USER_POST`、`NEWS_REPORT`、`COMPLAINT_RECORD`、`QUESTION_ANSWER`、`GENERAL_DISCUSSION`、`MARKETING_PROMOTION`、`OFFICIAL_RESPONSE`。投诉受理记录只能为 `COMPLAINT_RECORD`；无关内容只能为 `GENERAL_DISCUSSION` 且 `is_relevant=false`；`MARKETING_PROMOTION` 只用于真实营销宣传。

情感：`POSITIVE`、`NEUTRAL`、`NEGATIVE`、`MIXED`、`UNKNOWN`；立场：`SUPPORT`、`NEUTRAL`、`QUESTION`、`OPPOSE`、`UNKNOWN`；风险：`LOW`、`MEDIUM`、`HIGH`、`CRITICAL`。

业务分类（代码、中文名均唯一）：`COLLECTION_METHOD` 催收方式、`REPAYMENT_METHOD` 还款方式、`INTEREST_FEE` 息费收取、`CARD_ISSUANCE_REVIEW` 发卡审核、`CREDIT_REVIEW` 信贷审核、`CREDIT_REPORT_DISPUTE` 征信异议、`DATA_LEAK` 信息泄露、`QUESTIONABLE_TRANSACTION` 疑问交易、`ACCOUNT_SECURITY` 账户安全、`ACCOUNT_RESTRICTION` 账户限制、`TELEMARKETING` 电话营销、`INSURANCE_PRODUCT` 保险产品、`CARD_MARKETING` 卡片营销、`CARD_APPLICATION_TIME` 办卡时效、`INSTALLMENT_CARD` 分期卡。V1 使用 `primary_business_category_code`；相关正文必须取其中之一，无关正文为空。

## Ground Truth 与快照规则

`should_cluster=true` 时 `ground_truth_event_code` 必填且必须有同事件关系；为 `false` 时事件码为空，并必须填 `IRRELEVANT`、`POSITIVE_SINGLE`、`LOW_RISK_SINGLE` 或 `NO_SIMILAR_CONTENT`。`propagation_curve_code` 取 `STABLE`、`SLOW_GROWTH`、`RAPID_GROWTH`、`SECONDARY_OUTBREAK`。每条正文至少三条快照；高风险、潜在高风险、快速/二次发酵、KOL/媒体或跨平台内容为四至六条。二次发酵曲线先放缓后再次快速增长。`correction_flag=0`、`correction_reason` 为空表示 V1 不生成指标修正场景。

## 数据库兼容方案

Flyway V7 保持 `publisher_account.id`、`raw_public_opinion.id`、`public_opinion_event.id` 的 BIGINT 内部主键和既有业务唯一键不变，只为缺失的动态表补齐 `is_simulated + data_version` 及复合检索索引。`source_platform` 仍是 Flyway 维护的静态字典：导入只按代码、名称、性质和启用状态校验，绝不插入或更新平台记录。
