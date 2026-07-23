# M6.5 知识沉淀、审核与普通检索 MVP

## 状态机与审核

知识候选使用 `DRAFT → REVIEW_PENDING → APPROVED → PUBLISHED` 主链；`REVIEW_PENDING` 可 `REJECTED` 或退回 `DRAFT`，`DRAFT`、`REJECTED`、`PUBLISHED` 可归档。所有提交、通过、驳回、退回、发布与归档动作都追加写入 `knowledge_review_record`，不覆盖历史审核证据。发布仅允许 `APPROVED` 候选，且会校验启用的 Demo 部门配置及 CASE/SOP 必填内容。

## 数据模型

`V9011` 扩展 `knowledge_candidate` 的风险类型、生成模式、版本与更新人字段，并新增：

- `case_record` / `case_version`：案例主记录和不可覆盖的正文版本；
- `sop` / `sop_version` / `sop_step`：SOP 主记录、版本与有序步骤；
- `knowledge_review_record`：追加式审核日志；
- `knowledge_source_relation`：候选、案例、SOP 与事件、工单、案例等公开来源的追溯关系。

正式知识只返回 `CASE-*`、`CVER-*`、`SOP-*`、`SVER-*`、`STEP-*`、`KRV-*`、`KSR-*` 等公共编号，不返回 Snowflake 数值主键。

## 发布与来源追溯

CASE 发布会创建 `case_record`、CASE V1 版本，并关联候选、事件和可选工单。SOP 只能由候选审核发布；从案例提炼 SOP 时仅创建 `DRAFT` 候选，仍需人工编辑、审核与发布。SOP 发布保存至少三个有序步骤及案例来源关系。

## 普通检索

`POST /api/v1/knowledge/search` 只返回已发布 CASE 和当前有效 SOP。检索模式固定为 `MYSQL_FILTER_KEYWORD`，分数类型固定为 `RULE_BASED`，不是向量或语义相似度。

规则分数：issueCode 完全匹配 0.30、业务分类 0.20、风险等级 0.10、部门 0.10、关键词命中 0.10；分数归一化到 0—1，仅用于稳定排序与展示。CASE 和 SOP 以独立数组返回。

## 新增 API 和页面

- 候选：PATCH、提交、审核通过/驳回/退回、发布、归档、审核记录；
- 案例：列表、详情、版本、来源、提炼 SOP 候选；
- SOP：列表、详情、版本、来源；
- 检索：`POST /api/v1/knowledge/search`。

前端新增历史案例库、案例详情、SOP 管理、SOP 详情、知识检索；候选详情页提供 JSON 草稿编辑和审核操作，事件详情增加只读知识辅助区。

## 稳定 Demo

- 事件：`EVT-0215NY607ZWV6`
- 初始候选：`KC-0210MZTWW0000`
- 已发布案例：`CASE-021127MAC0000`，版本 `CVER-021127MAM0000`
- 从案例提炼的 SOP 候选：`KC-02112AGYG0000`
- 已发布 SOP：`SOP-02112AHCR0000`，版本 `SVER-02112AHD00000`

演示：进入知识候选，保存草稿、提交、审核通过、发布 CASE；进入 CASE 详情提炼 SOP 候选，编辑至少三步后提交、通过、发布；到知识检索页以 `ISSUE_05` 或“分期手续费”检索；回到稳定事件详情查看知识辅助建议。所有知识均标记为 Demo 知识、非真实银行正式制度。

## 已知简化与 M7 兼容

本轮没有 JWT/RBAC、多级会签、全文中文分词、知识编辑后的正式版本创建、SOP 失效操作、向量检索或自动工单执行。候选编辑采用基础版本号检查。M7 可在保留 CASE/SOP 公共 API、来源关系和 `retrievalMode` 字段的前提下，引入 ModelGateway、Embedding、VectorStore 与重排序器；不得把规则分数伪装为向量语义相似度。
