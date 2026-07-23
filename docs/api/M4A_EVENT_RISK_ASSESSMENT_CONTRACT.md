# M4-A 事件级风险评估与演化预测合同

**状态：冻结候选（M4-A）**  
**OpenAPI 规范源：** [openapi.yaml](./openapi.yaml)  
**建议评估键：** `event-risk-baseline-v1`  
**建议规则版本：** `event-risk-rule-v1`

本文件只定义 M4-B 的输入边界、可解释评分基线、追加版本化持久化和只读查询合同。它不授权实现风险计算、批量 Runner、Controller、Mapper、前端、路由、人工复核或写接口。

## 1. 当前能力审计

### 1.1 仓库实际迁移与表结构

仓库普通 Flyway 迁移文件为 `V1` 至 `V7`、`V9002`、`V9003`、`V9004`；M3-A 报告记录的已执行基线是 `V9004`。本轮未连接任何数据库，因此未重新读取运行环境的 `flyway_schema_history`。

| 对象 | 审计结果 | 可否作为 M4 输入 |
| --- | --- | --- |
| `event_risk_assessment` | 不存在于迁移、实体和 Mapper。 | 否；M4-B 新建。 |
| `event_prediction_record` | 不存在于迁移、实体和 Mapper。 | 不新建；当前会与一份事件风险评估中的趋势/概率重复。 |
| `public_opinion_event.current_risk_level`、`potential_risk_level`、`priority_code` | 存在；M3-A 聚合在生成事件时写入。 | 仅可作 M3 聚合摘要对照，不能作为 M4 输出覆盖目标。 |
| `metric_snapshot` | `content_id`、`snapshot_at`、like/favorite/comment/repost/share/view 累计计数；`(content_id,snapshot_at)` 唯一。 | 是，严格取 `snapshot_at <= assessment_time`。 |
| `publisher_account` | `publisher_type_code`、`verified`、`follower_count`；正文可无 publisher。 | 是，缺 publisher 时该特征不可用。 |
| `content_propagation_relation` | source/target 内容、`relation_type_code`、`related_at`、数据版本；无传播强度或转发次数。 | 是，可作为传播关系证据；不可虚构强度。 |
| `content_analysis` | `analysis_key`、`analysis_status`、分析/潜在分数等级、情感、风险标记、置信度、`result_json`、模型审计字段。 | 是；首选 `llm-analysis-v1` + `SUCCESS`。 |
| `event_content_relation` | M3-A 保存 `PRIMARY_CONTENT`、`aggregation_key`、`aggregation_basis`、关系置信度。 | 是，仅限 `aggregation_key=rule-event-cluster-v1` 和 `relation_type_code=PRIMARY_CONTENT`。 |

已有 Java 枚举包含 `RiskLevel`（LOW/MEDIUM/HIGH/CRITICAL）、`EventStatus`、`RiskTriggerCode`、`PublisherType`、`EventRelationType`；没有 `TrendDirectionCode` 或事件风险评估状态枚举。OpenAPI 中已有旧 `RiskTrendCode`，但其没有 `INSUFFICIENT_DATA`，故 M4 新合同使用独立 `TrendDirectionCode`。

`ContentAnalysis`、`PublicOpinionEvent` 与 `EventContentRelation` Java 实体仍未映射 V9002/V9003 新增的审计/聚合字段；当前 M3 查询已使用专门的行投影和 SQL。M4-B 也应使用新的风险输入投影/Mapper，而不是扩展这些过期实体后假定所有字段已被持久化框架自动映射。`content_propagation_relation` 当前也没有对应持久化实体/Mapper，现有分析通过 JDBC 读取。

### 1.2 重要缺口

- `SemanticRiskSignals.evidenceReliability` 在 Agent 内存模型中存在，但当前 `content_analysis.result_json` 未保存该字段；M4 不得把它当成可读数据库特征。
- `content_analysis` 对相同 `(content_id, analysis_key)` 是 upsert，不保存同键历史情感版本；情绪升级只能在不同成员内容的发布时间窗口比较，不能比较同正文历史修订。
- 不存在已落库的案例库、相似度索引或历史处置结果；历史相似性在 M4 必须为不可用。
- `content_propagation_relation` 没有曝光/转发强度，且空关系集不能证明“没有传播”；只能作为关系证据补强。
- M3-A 的 47 个事件中 46 个是单帖事件。单帖/单时间点事件通常不能得出上升、下降或二次爆发趋势。

## 2. 特征映射与缺失策略

| 维度 / 因子 | 实际来源表与字段 | 计算基线 | 不可用条件 |
| --- | --- | --- | --- |
| 内容敏感度 | `content_analysis.current_risk_score`、`risk_level_code`、`result_json.riskTypeCodes`、`relevance_code` | 成员有效分析的置信度加权均值；无分数时等级映射 LOW=25、MEDIUM=50、HIGH=75、CRITICAL=100；风险类型最多加 15 分并封顶 100。 | 无有效 LLM 且无可用规则兜底。 |
| 当前热度 | `metric_snapshot` 的最新累计互动 | 每成员最新 `like+favorite+comment+repost+share` 求和；`100*ln(1+E)/ln(1001)`，封顶 100。 | 所有成员在评估时点前无快照。 |
| 影响范围 | `event_content_relation`、`raw_public_opinion.platform_id`、`content_propagation_relation` | 主成员数、去重平台数和可观测传播边各自归一化后再归一加权。 | 主成员关系缺失是数据异常；传播边缺失只不参与传播子项。 |
| 主体影响力 | `publisher_account.follower_count`、`verified`、`publisher_type_code` | `0.7*log` 粉丝分 + `0.3*类型分`；KOL/记者/媒体=100，认证个人/专家=75，其他=35。 | 所有成员均无 publisher。 |
| 证据可信度 | `content_analysis.confidence`、`result_json.evidence` | 有效分析置信度均值乘以存在至少一条可追溯 evidence 的成员占比，转为 0–100。 | 无有效 LLM；不得使用未持久化的 `evidenceReliability`。 |
| 互动增长 | 每成员最近至少两条 `metric_snapshot` | 聚合最近两事件时间点的互动增量/小时，按 `100*min(1,growthRate/2)`。 | 少于两个不同事件时间点。 |
| 跨平台扩散 | PRIMARY 成员对应 `source_platform.platform_code`；可选传播边 | `min(100, 50*(platformCount-1)+50*crossPlatformPropagationFlag)`。 | 成员平台缺失；一平台是已观测的 0，不等于缺失。 |
| 媒体/KOL 介入 | `publisher_type_code`、`verified`、`content_analysis.is_media_report` | 事件成员中媒体/记者/KOL/认证账号占比和最高类型分。 | 所有成员无 publisher 且无有效分析媒体标记。 |
| 历史相似性 | 无现有表 | 固定 `null`、`available=false`。 | M4 全部事件；等待 M7 案例/检索能力。 |
| 情绪升级 | 成员 `published_at` + 有效分析 `sentiment_code` | 至少两个发布时间窗口内负面率增量；`max(0, laterNegativeRate-earlierNegativeRate)*100`。 | 少于两个窗口或任何窗口没有有效分析。 |

缺失特征从分子和分母同时移除，绝不以 0 进入分数。每个缺失因子都在 `factorContributions` 中保存 `available=false`、`rawScore=null`、`normalizedWeight=null` 和原因。

## 3. 评分、趋势、概率和置信度

### 3.0 `event-risk-rule-v1` 工程候选基线

以下参数仅用于当前 Demo、离线评估和工程验证，不代表正式业务风险政策；后续必须根据真实数据、人工标签和业务确认校准。

- 内容敏感度风险类型加分：`min(15, distinctRiskTypeCount * 5)`。只统计最终选中的有效内容分析中的非空去重 `riskTypeCode`；不得从标题、Ground Truth 或其他字段推测。
- 影响范围：`memberScore=min(memberCount/5,1)*100`、`platformScore=min(distinctPlatformCount/3,1)*100`、`propagationScore=min(distinctPropagationEdgeCount/10,1)*100`；可用子项按 `0.40/0.30/0.30` 重新归一化。成员仅限 `PRIMARY_CONTENT`，平台和传播边去重；整项数据源不可用时为 `null`。
- 粉丝分：`100 * min(1, ln(1+followerCount) / ln(1+1_000_000))`。`null` 不可用、`0` 为有效零分、负数为数据异常；主体影响力仍为 `0.70*followerScore + 0.30*publisherTypeScore`。
- 趋势默认只观察 `assessment_time` 前最近 24 小时。事件级 `growthRate=(latestValue-previousValue)/max(abs(previousValue),1)`：`<=-0.10` 为 `DECLINING`，`(-0.10,0.10)` 为 `STABLE`，`[0.10,0.50)` 为 `SLOWLY_RISING`，`>=0.50` 为 `RAPIDLY_RISING`。不足两个不同时间点、间隔为零或不能形成有效信号时为 `INSUFFICIENT_DATA`；计数器回退是数据异常，不直接证明下降，并降低 confidence。
- `SECONDARY_OUTBREAK` 优先于普通趋势：至少四个不同时间点、跨度至少 6 小时、此前局部峰值回落至少 20%、从低点到最新值增长至少 50%，且最新值达到此前峰值至少 80%。不得在只增不减的原始累计计数上伪造回落。
- 完整度：`currentCompleteness` 与 `potentialCompleteness` 分别为各自可用特征的配置权重和；`overallCompleteness=0.50*current+0.50*potential`。证据可信度和历史相似性固定不可用，仍扣减完整度；工程候选上限为 `0.85`。confidence 仍使用本合同独立公式，不得等同完整度。

本轮 B2 明确覆盖 M4-A 的早期审计表述：未持久化的 `SemanticRiskSignals.evidenceReliability` 固定为不可用，不得由其他字段推测。`historicalSimilarity` 同样固定不可用。

### 3.0.1 语义处置门（V2 校正）

热度、成员数、跨平台覆盖、传播边和发布主体影响力是**风险放大特征**，不是事件成立的独立风险证据。先对每个 `PRIMARY_CONTENT` 选择有效内容研判（`llm-analysis-v1 SUCCESS` 优先，`rule-analysis-v1 SUCCESS` 仅作兜底），再判断该事件是否进入风险处置评分：

- 负向情感，或存在标准 `riskTypeCode`，才构成成员风险信号；
- 成功 LLM 信号权重为 `1.0`，规则兜底信号权重为 `0.60`；
- 当风险信号权重占全部选中成员分析权重至少 `0.40` 时，事件才进入处置评分；
- 未达到门槛的正向、无关或整体非负向事件，当前/潜在风险均保持 LOW，且审计中记录 `NON_DISPOSAL_POSITIVE_OR_IRRELEVANT_CONTENT`；其热度、传播、KOL/媒体等放大特征记为 0，不得单独推升风险；
- 无有效内容研判时同样不允许以热度直接生成高风险，并记录 `NO_VALID_CONTENT_ANALYSIS`。

该门仅影响工程验证规则 `event-risk-rule-v1`；它不是以 Ground Truth 进行的模型修正，也不改变 M2 分析历史或 M3 聚合摘要。

令 `clamp(x)=min(100,max(0,x))`；`A` 是可用特征集合，`w` 是配置权重。任何维度的得分均为：

```text
score = Σ(w_i * rawScore_i) / Σ(w_i), i ∈ A
```

### 当前风险

| 因子 | 权重 |
| --- | ---: |
| 内容敏感度 | 0.25 |
| 当前热度 | 0.25 |
| 影响范围 | 0.20 |
| 发布主体影响力 | 0.15 |
| 证据可信度 | 0.15 |

`currentRisk.score` 是上述可用权重归一化结果。等级沿用已存在风险边界：0–39 LOW、40–59 MEDIUM、60–79 HIGH、80–100 CRITICAL；所有因子不可用时，分数和等级均为 `null`。

### 潜在风险

| 因子 | 权重 |
| --- | ---: |
| 互动增长 | 0.30 |
| 跨平台扩散 | 0.20 |
| 媒体/KOL 介入 | 0.20 |
| 历史相似性 | 0.15 |
| 情绪升级 | 0.15 |

`historicalSimilarity` 在 M4 固定不可用，故其他可用因子按总可用权重归一化，而不是把 15% 记为 0。潜在风险等级使用同一边界；无可用因子则为 `null`。

### 趋势与发酵概率

事件时间点由所有 PRIMARY 成员在 `assessment_time` 前的指标快照组成。每个事件时间点的互动量是“每成员截至该时间点的最新累计互动”之和，避免未来快照泄漏。

- 少于两个不同时间点：`direction=INSUFFICIENT_DATA`；不得标记 RAPIDLY_RISING、DECLINING 或 SECONDARY_OUTBREAK。
- 恰有两个时间点：按每小时互动增量标记 STABLE、SLOWLY_RISING 或 RAPIDLY_RISING；不得标记 DECLINING。
- 至少三个时间点：比较最近与前一窗口的增量速度；近期速度明显降低可为 DECLINING。
- 至少四个时间点且出现“先回落、后快速回升”模式，才可标记 SECONDARY_OUTBREAK。

M4 基线概率为可用项归一化的候选校准式：

```text
P(escalation) = clamp01(
  (0.60 * potentialRisk.score / 100 +
   0.25 * engagementGrowth / 100 +
   0.15 * trendAcceleration) / availableWeight
)
```

其中 `trendAcceleration` 仅在至少三个时间点可用；否则从分母移除。该式不是已训练概率模型，必须在独立离线评估后才允许校准系数。

### 数据完整度与置信度

`dataCompleteness` 分别记录内容分析、指标、发布者、传播、历史相似性覆盖率；`overall` 按上述当前/潜在因子的配置权重计算。历史相似性明确为 0 覆盖率，不代表风险分数 0。

```text
sourceReliability =
  mean(LLM confidence)                         # 仅 LLM
  0.70 * mean(rule confidence)                 # 仅规则兜底
  weighted mean(LLM, 0.70 * rule)              # MIXED

confidence = clamp01((0.65 * overallCompleteness + 0.35 * sourceReliability) * temporalFactor)
```

`temporalFactor=1.0`（至少两个指标时间点），否则 `0.8`。无有效 LLM 时允许选择最新 `rule-analysis-v1` 的 SUCCESS 结果，但 `analysisSource=RULE_FALLBACK` 或 `MIXED`，并按上式降级；两者都无时为 `UNAVAILABLE`。`FAILED` 仅表示计算执行异常，`PARTIAL` 表示已持久化但数据不完整。

## 4. 时间边界、版本与幂等

- `assessment_time` 由显式 Runner 传入并持久化；所有内容、关系、分析、指标、发布者和传播数据都要求其业务时间/更新时间不晚于该时刻。
- 每个成员只选择最新有效 `llm-analysis-v1 SUCCESS`：`ORDER BY analyzed_at DESC, id DESC LIMIT 1`；无此记录时才选择 `rule-analysis-v1 SUCCESS`，同样稳定排序。
- 输入快照包含：M3 `aggregation_key/fingerprint`、成员 relation id/content id/更新时间、所选分析 id/状态/时间/结果 JSON SHA-256、参与指标 id/时间/计数、publisher id/字段、传播 relation id/时间、评估键、规则版本、评估时点及固定阈值配置。
- 对该有序 Canonical JSON 计算 SHA-256，得到 `input_fingerprint`。`UNIQUE(event_id, assessment_key, input_fingerprint)` 保证完全相同输入的重跑直接复用已保存行。
- 新成员、关系、所选分析、评估时点前的指标快照、发布者或传播数据改变时，输入指纹改变；事务内取得该事件/键的下一个 `assessment_version` 后追加新行，历史永不 UPDATE/DELETE。
- M4-B 应以事件行锁或等价串行化机制分配版本，并先按唯一键查询；唯一键冲突时读取既有版本返回。

## 5. 推荐数据库变更（M4-B，不在本轮执行）

以仓库迁移末端和 M3-A 报告为依据，建议文件名为 `V9005__create_event_risk_assessment.sql`。M4-B 编写前必须在隔离库验证 `flyway_schema_history` 的最新已安装普通迁移确为 `9004`，且不得修改 `V9003` 或 `V9004`。

只新增一张不可变主表 `event_risk_assessment`，避免创建和主表趋势字段重复的 `event_prediction_record`：

```text
id BIGINT PK; event_id BIGINT FK; assessment_key VARCHAR(64); assessment_version INT;
rule_version VARCHAR(64); assessment_time DATETIME(3); input_fingerprint CHAR(64);
assessment_status VARCHAR(16); current_risk_score DECIMAL(5,2) NULL;
current_risk_level VARCHAR(16) NULL; potential_risk_score DECIMAL(5,2) NULL;
potential_risk_level VARCHAR(16) NULL; trend_direction VARCHAR(32);
escalation_probability DECIMAL(5,4) NULL; confidence DECIMAL(5,4);
data_completeness DECIMAL(5,4); analysis_source_code VARCHAR(32);
feature_snapshot JSON; factor_contributions JSON; evidence JSON; created_at DATETIME(3)
```

约束与索引：

- `UNIQUE(event_id, assessment_key, input_fingerprint)`；
- `UNIQUE(event_id, assessment_key, assessment_version)`；
- `INDEX(event_id, assessment_key, assessment_time DESC, id DESC)`；
- score/probability/confidence/completeness 的范围 CHECK；状态仅 `SUCCESS/PARTIAL/FAILED`。

不更新 `public_opinion_event.current_risk_level`、`potential_risk_level` 或 `priority_code`，也不增加最新记录指针。这样 M3-B 的冻结事件查询继续表达聚合摘要；M4 查询从风险历史表读取最新记录。若后续确需指针，必须在同一事务插入不可变版本后更新指针，并明确 M3/M4 字段语义迁移。

## 6. 正式 OpenAPI 合同与接口

OpenAPI 已新增以下只读路径和 Schema：

- `GET /api/v1/events/{eventId}/risk-assessments/latest`
- `GET /api/v1/events/{eventId}/risk-assessments`
- `EventRiskAssessment`、`CurrentRiskAssessment`、`PotentialRiskAssessment`、`TrendAssessment`、`RiskFactorContribution`、`RiskEvidence`、`RiskAssessmentSummary`、分页与 Success/Error envelopes。

接口不提供写入。M4 生成只能由内部 Service 和显式 Runner 触发；没有已冻结的用户操作、状态机或权限模型支持公开写接口。

## 7. M4-B 实现清单与验收测试

建议新增：

- `event/risk/`：输入装载、特征计算、评分、趋势、指纹、持久化编排和显式 Runner；
- `event/risk/query/`：只读 Mapper、Service、DTO、Controller、错误处理；
- `EventRiskAssessment` 实体、Mapper XML、`V9005`；
- 单元测试：权重归一化、缺失不为 0、LLM 优先/规则降级、无未来泄漏、两点趋势限制、指纹稳定性；
- 隔离 MySQL 测试：空库 Flyway、追加版本、重复指纹幂等、不同输入新版本、JSON 审计、回滚、M3 事件未被更新；
- 离线评估：仅在结果持久化后、独立模块中联结 Ground Truth，报告当前风险、潜在风险、趋势/升级概率校准与覆盖率；
- OpenAPI 结构和禁止字段扫描。

## 8. 未实现与待确认

- 不实现任何 M4-B 生产代码、Flyway、Runner、公开写接口、前端或权限体系。
- 热度归一化上限、趋势窗口长度、快速上升阈值、KOL 类型权重和概率系数是候选基线，需业务与离线评估确认。
- 历史相似性在 M7 前不可用；不允许模拟或使用 Ground Truth 填补。
- 传播表空记录是否代表“未观测”还是“确认无传播”需要数据采集口径确认；M4 默认前者。
