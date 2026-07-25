# M7-B CASE/SOP RAG Top K 结果收口报告

## 收口结论

本次将 RAG 检索明确为“候选 chunk 召回”和“最终知识条目返回”两个阶段。MySQL 中已发布 CASE 和当前有效 SOP 仍是唯一知识事实源，向量库仅提供可重建的语义召回索引。

为保持现有默认行为的兼容性，最终采用每类 `finalTopK=8`。默认候选数为 `max(8 × 3, 12)=24` 个 chunk；CASE 和 SOP 在聚合、融合与排序后分别最多返回 8 条。

## 修改前后的 Top K 语义

修改前只有 `topK=8`，代码实际使用 `max(topK × 3, 12)` 召回 24 个向量 chunk，但聚合后的 CASE/SOP 列表没有最终数量限制。因此配置名无法说明它控制候选基数还是最终返回数，“Top 24”也容易被误解为 24 个完整知识条目。

修改后配置为：

- `final-top-k`：每个知识类型最终最多返回的完整知识条目数，默认 8。
- `candidate-multiplier`：由最终条目数推导候选 chunk 数的倍率，默认 3。
- `minimum-candidate-top-k`：候选 chunk 数下限，默认 12。
- `candidateTopK=max(finalTopK × candidateMultiplier, minimumCandidateTopK)`。

`RAG_FINAL_TOP_K` 是新环境变量。旧 `RAG_TOP_K` 只在 YAML 中作为迁移兜底，Java 配置和检索代码不再使用语义模糊的 `topK`。

## 为什么召回 chunk、返回 CASE/SOP

CASE 的背景、风险、处置、结果等内容以及 SOP 的适用条件、步骤等内容具有不同语义。拆成 chunk 能让查询命中最相关的局部内容，但用户和下游 Agent 消费的是完整 CASE/SOP，因此 chunk 只是候选证据，不能独立占据最终结果名额。

向量结果先经过现有 issueCode、businessCategory、departmentCode、riskLevels 业务过滤，再按 `knowledgeType + ":" + knowledgePublicId` 聚合。这样即使 CASE 与 SOP 将来使用相同公共编号，也不会相互覆盖。

## 聚合、打分和排序

同一知识的多个 chunk 聚合规则为：

- `vectorScore` 取所有命中 chunk 的最高分；
- `matchedChunks` 使用保持首次命中顺序的去重集合；
- 向量命中原因与原规则原因合并后按首次出现顺序去重；
- 同一个 CASE/SOP 只占一个最终名额。

存在向量命中时继续使用原融合公式：

```text
finalScore = (vectorScore × vectorWeight + ruleScore × ruleWeight)
             / (vectorWeight + ruleWeight)
```

没有向量命中的 MySQL 知识使用 `vectorScore=null`、`finalScore=ruleScore`。结果按 `finalScore` 降序排列；同分时按 CASE/SOP 公共编号升序稳定排序。

CASE 表达历史经验和处置效果，SOP 表达当前标准流程和执行步骤，职责不同，因此两组分别执行 `limit(finalTopK)`，不合并成总榜。

## 统计和 fallback

响应以向后兼容方式新增：

- `candidateTopK`
- `candidateChunkCount`
- `filteredChunkCount`
- `aggregatedKnowledgeCount`
- `finalTopKPerType`

日志同时区分向量库返回的候选 chunk 数和业务过滤后的 chunk 数。

RAG 未启用、VectorStore 不存在、索引未就绪或向量查询抛出异常时，接口继续返回 MySQL 规则检索结果，标记 `fallbackUsed=true`，并保留 `vectorScore=null`、`ruleScore` 和 `finalScore=ruleScore`。向量故障不会使知识检索接口整体失败。

## 测试与验证

新增测试覆盖：

1. 倍率计算得到候选数 15，以及不足时使用下限 12；
2. 同一 CASE 三个 chunk 聚合为一条、取最高向量分并保留三个去重 chunk；
3. 8 个 CASE、7 个 SOP 分别截断为 Top 5 且保持降序；
4. 过滤后仅剩两个知识条目时不补入不符合条件的数据；
5. 向量查询失败时回退 MySQL；
6. 同分按公共编号稳定排序；
7. CASE 与 SOP 公共编号相同时仍分别聚合。

专项测试命令：

```bash
cd backend
./mvnw -q -Dtest=RagPropertiesTest,KnowledgeHybridSearchServiceTest test
```

专项测试已通过。

完整验证结果：

```text
./mvnw -q test
Tests: 188, Failures: 0, Errors: 0, Skipped: 11
BUILD: 通过

npm run build
TypeScript project build: 通过
Vite production build: 通过
```

前端构建仍有既有的单个 chunk 超过 500 kB 提示，不影响构建成功，本次未扩大到前端拆包优化。

## 兼容性与明确边界

现有响应字段和 CASE/SOP 分组保持不变，统计字段仅新增。默认最终 Top K 选择 8，以保持旧配置默认值；唯一行为收紧是每类结果现在明确最多返回 8 条。部署配置建议从 `RAG_TOP_K` 迁移到 `RAG_FINAL_TOP_K`，旧变量当前仍可用作兜底。

本次未修改 CASE/SOP 业务数据结构、知识审核发布状态机、处置建议 Agent Prompt/Schema，也未改变 MySQL 事实源边界。未实现 BM25、RRF、Cross-Encoder reranker、Chroma、Elasticsearch 或 OpenSearch。
