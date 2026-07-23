# M3 事件聚合基线报告

- 执行时间：2026-07-21T21:23:53.242565
- 聚合 traceId：`m3-event-aggregation-58a09ff0-eb23-444a-ac4d-5803c2e5c981`
- 聚合规则：`rule-event-cluster-v1`
- Demo 清单：`docs/demo/M2_DEMO_CONTENT_IDS.csv`
- analysis_key：`llm-analysis-v1`
- dry-run：`false`

## 配置

- 时间窗口：72 小时
- 文本相似度阈值：0.65
- 高文本相似度阈值：0.85
- 要求业务分类匹配：true

- 允许单帖事件：true

## 结果

- 清单输入：50
- 有效 M2 SUCCESS 分析：50
- 聚合内容：48
- 跳过：2
- 失败：0
- 事件：47
- 关系：48
- 单帖事件：46
- 最大成员数：2

## 事件业务分类分布

- `ACCOUNT_RESTRICTION`：5
- `ACCOUNT_SECURITY`：2
- `CARD_MARKETING`：6
- `COLLECTION_METHOD`：4
- `CREDIT_REPORT_DISPUTE`：4
- `DATA_LEAK`：5
- `INSTALLMENT_CARD`：1
- `INTEREST_FEE`：7
- `QUESTIONABLE_TRANSACTION`：2
- `REPAYMENT_METHOD`：11

## 事件当前风险分布

- `CRITICAL`：1
- `HIGH`：6
- `LOW`：28
- `MEDIUM`：12

## 事件潜在风险分布

- `CRITICAL`：3
- `HIGH`：13
- `LOW`：24
- `MEDIUM`：7

## 聚合内容平台分布

- `BAIDU_TIEBA`：5
- `DAXIANG_NEWS`：5
- `DOUYIN`：4
- `FINANCE_OBSERVER`：5
- `HEIMAO`：5
- `KUAISHOU`：5
- `NATION_12315`：3
- `WEIBO`：5
- `XIAOHONGSHU`：5
- `ZHIHU`：6

## 事件规模分布

- `1`：46
- `2`：1
- 平均成员数：1.02
- 中位成员数：1
- 最大成员数：2

## 跳过和失败

- `SKIPPED:IRRELEVANT_CONTENT`：2

## 代表事件

- `c772b71fcb749170`：财经观察｜征信记录讨论的模拟报道；分类=CREDIT_REPORT_DISPUTE；风险=LOW/LOW；成员=[1060, 1082]
- `0e4b5e10797e6718`：体验/提醒｜我的太阳花信用卡信用卡年费体验；分类=INTEREST_FEE；风险=MEDIUM/HIGH；成员=[601]
- `0be749428eaecf38`：对催收管理规则的一点观察｜口播摘要；分类=COLLECTION_METHOD；风险=MEDIUM/HIGH；成员=[603]
- `9ce6e29b2909f1c7`：关于信息泄露的一次记录｜口播摘要；分类=DATA_LEAK；风险=LOW/MEDIUM；成员=[611]
- `c19efde26396f6be`：如何看待权益缩水的处理规则？；分类=CARD_MARKETING；风险=MEDIUM/HIGH；成员=[632]

## 已知限制

- 仅处理冻结的 50 条 M2 Demo 内容。
- 使用确定性规则与字符 n-gram Jaccard，不使用 Embedding 或外部模型。
- 未实现人工拆分/合并、部门路由、RAG、SOP 或前端真实事件页。
- Ground Truth 未被聚合运行时读取；仅可在后续独立评估中使用。
- 同一 aggregation_key 采用事务内全量原子替换；事件编码和 fingerprint 仅由 aggregation_key 与排序后的成员 content_id 生成。第二次同配置执行后应通过运行审计和稳定 fingerprint 复核幂等性。
- 后续 M3-B 再引入人工拆分/合并与独立聚合质量评估，不改变本基线的输入边界。

## 幂等验证

- 已核对两次 `SUCCESS` 运行：`2026-07-21 18:34:59.666` 与 `2026-07-21 21:23:53.087`。
- 两次计数一致：输入 50、聚合 48、跳过 2、失败 0、事件 47、关系 48。
- 当前事件表保留 47 个 `rule-event-cluster-v1` 事件；事件编码由稳定 fingerprint 派生，不依赖数据库自增 ID。

## M3-A 基线冻结

`rule-event-cluster-v1` 已冻结。

后续如需调整时间窗口、文本相似度、候选评分、实体匹配或聚类策略，必须创建新的 `aggregation_key`，例如 `rule-event-cluster-v2`。不得使用新规则覆盖、重写或删除 V1 的事件、成员关系、执行记录和审计证据。

- Demo 清单：`docs/demo/M2_DEMO_CONTENT_IDS.csv`
- Demo 清单 SHA-256：`2e217edb7c780cc06734d1fb59e5e8c09c2c40ee9847b5d6cca7d879c535079e`
- 聚合配置：`aggregation_key=rule-event-cluster-v1`，`analysis_key=llm-analysis-v1`，时间窗口 72 小时，文本相似度阈值 0.65，高相似度阈值 0.85，要求业务分类匹配，允许单帖事件。
- 成功执行一：`2026-07-21 18:34:59.666`，统计为 `50 / 48 / 2 / 0 / 47 / 48`（输入 / 聚合 / 跳过 / 失败 / 事件 / 关系）。
- 成功执行二：`2026-07-21 21:23:53.087`，统计为 `50 / 48 / 2 / 0 / 47 / 48`。
- 代码快照时间：`2026-07-21 21:38:00 CST`。
- 数据库迁移基线：Flyway `V9004`；M3-A 所用迁移为 `V9003`、`V9004`，均不再修改。

### 保护边界确认

- 普通查询接口不会执行聚合：Runner 仅在 `event-aggregation` profile 激活且 `opinion.event-aggregation.enabled=true` 时执行。
- 写入、替换和查询均以 `aggregation_key` 作为边界；新增 V2 使用独立 key，不能隐式覆盖 V1。
- 事件和关系记录保存 `aggregation_key`，运行审计也保存该 key；事件 fingerprint 将 key 纳入哈希输入，支持跨版本追溯与区分。
- 重跑会保留 `event_aggregation_run` 与 `event_aggregation_detail` 历史记录；旧的被替换事件引用按 `V9004` 置空，审计内容本身保留。

### M3-A 验收结论

M3-A 规则事件聚合基线已冻结并验收通过。后续 M3-B 仅可读取该基线或以新的 `aggregation_key` 创建新版本，不得修改 V1 真实结果与审计证据。

## M3 业务分诊调整方向

后续事件聚合规则调整进入 `rule-event-cluster-v2`，不得覆盖 `rule-event-cluster-v1`。

- HIGH / CRITICAL 单条负向舆情可以立即形成事件，并进入人工复核。
- LOW / MEDIUM 单条舆情不应立即形成事件，应先作为 `WATCHING_SINGLETON` 观察对象进入聚合审计。
- 在观察时间窗口内出现第二条相似内容、传播扩大或指标异常时，才升级为正式事件。
- 正向或非处置内容不进入风险处置展示；若后续要在源头完全排除正向内容，需要将内容级 `sentiment_code` 纳入 M3-V2 聚合输入，并作为独立规则版本验收。
