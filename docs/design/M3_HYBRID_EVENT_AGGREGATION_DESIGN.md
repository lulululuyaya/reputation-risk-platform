# M3 第二阶段混合事件聚合设计

**状态：设计冻结并进入实现**  
**适用范围：事件聚合模块 `event/aggregation`**  
**不适用范围：前端展示改版、工单状态机、知识治理状态机、路由审批流重构**

## 1. 背景与目标

当前事件聚合主线是确定性规则聚合：先由 M2 内容分析得到结构化字段，再由 M3 聚合模块根据来源、业务问题、业务分类、时间窗口和中文字符 3-gram 相似度形成事件。第二阶段不推翻这条主线，而是在规则候选召回基础上补充语义特征和灰区复核。

目标链路：

```text
规则候选召回
  ↓
可解释综合评分
  ↓
Embedding 语义相似度补充
  ↓
LLM 仅复核灰区
  ↓
人工最终纠错
  ↓
Ground Truth 离线评估
```

## 2. 当前能力检查结论

### 2.1 第一阶段基线

当前仓库已有：

- `RuleEventAggregator`：确定性规则聚合。
- `EventAggregationService`：读取 M2 分析结果，写入 `public_opinion_event`、`event_content_relation`、`event_aggregation_run`、`event_aggregation_detail`。
- `aggregation_key` 与 `aggregation_fingerprint`：用于规则版本边界与可追溯。
- `aggregation_basis`：保存聚合证据 JSON。
- `event_aggregation_run/detail`：保存运行与内容处理审计。

当前仓库内未发现生产聚合读取 Ground Truth，也没有使用 LLM 对全部舆情进行全量聚类。

### 2.2 候选获取方式

当前候选比较发生在内存中的已形成 cluster 内，主要依据：

- `sourceUrl` 一致；
- `issueCode` 一致；
- `businessCategory` 一致；
- 中文字符 3-gram Jaccard；
- 发布时间差；
- 高风险单帖事件策略。

第二阶段会保留这些候选来源，并增加召回原因与 Top-K 控制，避免无界全量两两比较。

### 2.3 Embedding 与向量检索能力

当前项目已有 Spring AI `EmbeddingModel` 与知识资产 SimpleVectorStore：

- `application-rag.yml`
- `KnowledgeVectorIndexService`
- `KnowledgeVectorSearchService`
- `RagVectorStoreConfiguration`

事件聚合可安全复用 `EmbeddingModel` 适配能力，但不复用知识库向量索引作为事件归属依据。事件聚合需要独立的内容向量缓存与审计，避免把知识资产检索结果混入事件关系判断。

### 2.4 模型网关能力

当前已有 OpenAI-compatible 模型网关：

- `ModelGateway`
- `HttpModelGateway`
- `ModelRequest`
- `ModelResponse`

第二阶段复用该网关做灰区关系复核。LLM 只处理综合评分处于灰区的候选关系，不创建事件、不更新数据库、不生成不存在的业务分类。

### 2.5 M2 可用字段

当前聚合输入可使用：

- `issueCode`
- `businessCategory`
- `coreAppeal`
- 当前风险与潜在风险
- `confidence`
- `result_json`
- 标题、正文、平台、发布者粉丝数、发布时间、指标互动量

实体字段尚未形成稳定生产字段，本阶段以轻量关键实体抽取作为可解释特征，后续可替换为正式 M2 实体输出。

### 2.6 Ground Truth

当前 Ground Truth 位于：

- `data/mock/simulation_ground_truth.csv`
- `mock_ground_truth`

可用字段包括 `content_id`、`should_cluster`、`ground_truth_event_code`、`primary_business_category_code`、风险等级、标签版本等。第二阶段仅在独立评估模块读取，不进入生产聚合决策链路。

## 3. 架构边界

必须保持：

- 事件身份稳定；
- 聚合规则版本可追溯；
- 规则为主；
- 人工可纠错；
- 所有匹配结果可解释；
- LLM 不进行全量聚类；
- 向量相似度只是特征，不是唯一真相；
- Ground Truth 不进入生产聚合链路；
- 模型与向量服务不可用时自动降级为纯规则。

## 4. 候选召回

候选来源：

| 来源 | 说明 | 召回原因 |
|---|---|---|
| 规范化 sourceUrl | 同一来源或同一转载链接 | `SAME_SOURCE_URL` |
| issueCode + 时间窗口 | 同一业务问题且发布时间接近 | `ISSUE_CODE_MATCH`、`WITHIN_TIME_WINDOW` |
| businessCategory + 关键实体 | 同一业务分类且关键实体重合 | `BUSINESS_CATEGORY_MATCH`、`ENTITY_OVERLAP` |
| 字符相似度 Top-K | 3-gram Jaccard 召回 | `TEXT_SIMILARITY_ABOVE_THRESHOLD` |
| Embedding Top-K | 语义向量相似度召回 | `EMBEDDING_SIMILARITY_ABOVE_THRESHOLD` |
| 同源/引用/传播关系 | 已存在传播关系或引用关系 | `PROPAGATION_RELATION_MATCH` |

实现原则：

- 每条新内容只从当前可见事件或 cluster 中召回 Top-K 候选。
- 每个候选保存召回原因。
- 不对全部内容或全部事件做无界两两比较。
- 候选不足时按原有高风险单帖策略处理。

## 5. 综合评分

综合评分不是黑盒分数。每个候选关系必须保存：

- 每个特征的原始值；
- 每个特征的权重；
- 每个特征的贡献；
- 最终分数；
- 聚合规则版本；
- 决策阶段；
- 是否调用 Embedding；
- 是否调用 LLM；
- 降级原因。

默认特征：

| 特征 | 默认权重 | 说明 |
|---|---:|---|
| sourceUrl 一致 | 0.30 | 强证据 |
| issueCode 一致 | 0.18 | 业务问题一致 |
| businessCategory 一致 | 0.10 | 业务大类一致 |
| coreAppeal 相似度 | 0.12 | 核心诉求相似 |
| 中文 3-gram Jaccard | 0.12 | 文本字面相似 |
| Embedding cosine | 0.12 | 语义相似 |
| 发布时间距离 | 0.06 | 越近分越高 |
| 关键实体重合 | 0.06 | 轻量实体重合 |
| 同源传播关系 | 0.10 | 引用、转载、同源 |
| M2 置信度 | 0.04 | 两侧置信度均值 |

阈值分段：

- `score >= autoMergeThreshold`：自动加入事件；
- `score <= autoSeparateThreshold`：保持独立或创建新事件；
- 其余：灰区，进入 LLM 或人工复核。

## 6. Embedding 策略

事件聚合复用 Spring AI `EmbeddingModel`，但不强制复用知识向量库。

策略：

- `opinion.event-aggregation.embedding-enabled=false` 为默认值；
- Embedding 模型名称和版本可配置；
- 预处理文本由 `title + body + coreAppeal + businessCategory + issueCode` 稳定拼接；
- 对预处理文本计算 SHA-256；
- 以 `content_id + embedding_model + text_fingerprint` 做缓存键；
- 向量生成失败时记录降级原因，并继续纯规则聚合；
- 向量相似度只作为综合评分特征；
- 不重复生成同一内容同一模型同一文本指纹的向量。

## 7. LLM 灰区复核

LLM 输入：

- 当前事件摘要；
- 当前事件代表内容；
- 候选新舆情；
- `issueCode`
- `businessCategory`
- `coreAppeal`
- 关键实体；
- 发布时间差；
- 字符相似度；
- Embedding 相似度；
- 规则匹配证据。

输出固定 JSON Schema：

```json
{
  "sameEvent": true,
  "confidence": 0.82,
  "reasons": [],
  "conflicts": [],
  "manualReviewRequired": false
}
```

约束：

- 只在灰区调用；
- JSON 结构化校验失败则降级；
- 超时、网络失败、模型关闭均不阻塞聚合；
- LLM 只返回复核建议，不直接写数据库；
- 低置信度结果进入人工复核；
- 审计记录模型、Prompt、版本、耗时和摘要，不保存敏感密钥。

## 8. 离线评估

Ground Truth 只由独立评估模块读取。

评估输出：

- Pairwise Precision；
- Pairwise Recall；
- Pairwise F1；
- 误合并数量；
- 漏合并数量；
- 单帖事件比例；
- 事件规模分布；
- 按 issueCode 的指标；
- 规则-only；
- 规则 + Embedding；
- 规则 + Embedding + LLM 灰区复核；
- LLM 调用数量；
- 平均延迟；
- 降级次数；
- 典型误合并、漏合并、LLM 修正成功、LLM 错误案例。

评估模块不得向 `public_opinion_event` 或 `event_content_relation` 写入生产结果。

## 9. 特性开关

新增配置集中在 `opinion.event-aggregation`：

- `hybrid-enabled`
- `embedding-enabled`
- `llm-review-enabled`
- `embedding-model`
- `candidate-top-k`
- `auto-merge-threshold`
- `auto-separate-threshold`
- `gray-zone-lower-bound`
- `gray-zone-upper-bound`
- `llm-min-confidence`
- `llm-timeout`
- `llm-max-retries`
- 各项评分权重

默认配置兼容无模型环境：Embedding 与 LLM 默认关闭，原规则结果保持可用。

## 10. 数据库新增

新增迁移：

- `event_content_embedding`：事件内容向量缓存；
- `event_semantic_match_audit`：候选关系评分、Embedding、LLM 与降级审计；
- `event_aggregation_evaluation_run`：离线评估运行摘要。

这些表不改变现有事件、工单、知识和路由表语义。

## 11. 测试策略

覆盖：

- Embedding 开启和关闭；
- Embedding 失败时规则降级；
- 灰区才调用 LLM；
- 高分/低分不调用 LLM；
- 相同输入幂等；
- 事件 fingerprint 不因输入顺序变化；
- 向量不重复生成；
- 评分解释完整；
- LLM JSON 非法或超时降级；
- 生产聚合模块不引用 `mock_ground_truth`；
- 固定评估集可复现；
- 工单、观察、知识和路由测试不回归。

## 12. 当前实现取舍

本阶段优先落地服务端核心能力和可测边界：

- 使用当前 cluster 内候选召回实现 Top-K 和解释；
- Embedding 通过 Spring AI `EmbeddingModel` 可选接入；
- LLM 灰区复核复用 OpenAI-compatible `ModelGateway`；
- 离线评估提供固定入口和报告；
- 默认不开启外部模型，保证本地开发环境稳定。

后续可将候选召回下沉为数据库增量查询，复用传播关系和人工纠错表进一步减少内存候选规模。
