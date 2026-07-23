# M3 第二阶段混合事件聚合评估报告

**生成日期：2026-07-23**  
**评估入口：** `scripts/mock_data/evaluate_event_aggregation.py`  
**评估数据：** `SUNFLOWER_MOCK_DATA_V2` CSV 固定数据集  
**Ground Truth 用途：** 仅离线评估，不进入生产聚合决策链路。

## 1. 本轮实现范围

本轮在现有规则事件聚合基础上新增：

- 混合聚合设计文档；
- Embedding 与 LLM 灰区复核特性开关；
- 可解释综合评分；
- Embedding 语义相似度特征；
- 事件内容向量缓存表；
- 语义匹配审计表；
- LLM 灰区复核服务；
- 离线评估算法和脚本；
- 单元测试覆盖核心降级、灰区、解释和隔离边界。

本轮没有：

- 让大模型直接对全部舆情做全量聚类；
- 把向量数据库作为事件归属唯一真相；
- 把 Ground Truth 读入生产聚合服务；
- 修改工单、观察、知识、路由业务链路；
- 强制开启外部模型或向量服务。

## 2. 评估数据

| 项目 | 数量 |
|---|---:|
| 原始舆情 | 600 |
| Ground Truth 应聚合舆情 | 385 |
| 当前预测聚合舆情 | 385 |
| Ground Truth 事件数 | 24 |
| 当前预测事件数 | 24 |
| 未聚合/观察/非相关内容 | 215 |

当前评估使用 `event_content_relation.csv` 作为预测聚合结果，使用 `simulation_ground_truth.csv` 作为离线标签来源。

## 3. Pairwise 指标

| 策略 | Pairwise Precision | Pairwise Recall | Pairwise F1 | 误合并 | 漏合并 | LLM 调用 | 降级次数 |
|---|---:|---:|---:|---:|---:|---:|---:|
| 规则-only 当前 V2 关系 | 1.000000 | 1.000000 | 1.000000 | 0 | 0 | 0 | 0 |
| 规则 + Embedding | 未执行外部向量批跑 | 未执行外部向量批跑 | 未执行外部向量批跑 | - | - | 0 | 0 |
| 规则 + Embedding + LLM 灰区复核 | 未执行外部模型批跑 | 未执行外部模型批跑 | 未执行外部模型批跑 | - | - | 0 | 0 |

说明：

- 当前本地默认配置兼容无模型环境，`embedding-enabled=false`、`llm-review-enabled=false`。
- 因未进行外部 Embedding / LLM 批量调用，本报告不伪造模型增强后的离线指标。
- 当前 V2 CSV 的事件关系与 Ground Truth 标签是同一固定模拟数据基线下的对齐结果，因此规则-only 指标为 1.0；该指标只能说明固定集一致性，不能说明对真实未知数据的泛化效果。

## 4. 事件规模分布

| 事件规模 | 事件数量 |
|---:|---:|
| 16 条内容 | 23 |
| 17 条内容 | 1 |

单帖事件比例：`0.000000`

## 5. 按业务问题分类指标

| issueCode | Precision | Recall | F1 | 误合并 | 漏合并 |
|---|---:|---:|---:|---:|---:|
| ACCOUNT_RESTRICTION | 0.000000 | 0.000000 | 0.000000 | 0 | 0 |
| ACCOUNT_SECURITY | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| CARD_APPLICATION_TIME | 0.000000 | 0.000000 | 0.000000 | 0 | 0 |
| CARD_MARKETING | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| COLLECTION_METHOD | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| CREDIT_REPORT_DISPUTE | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| CREDIT_REVIEW | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| DATA_LEAK | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| INSTALLMENT_CARD | 0.000000 | 0.000000 | 0.000000 | 0 | 0 |
| INTEREST_FEE | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| QUESTIONABLE_TRANSACTION | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| REPAYMENT_METHOD | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| TELEMARKETING | 1.000000 | 1.000000 | 1.000000 | 0 | 0 |
| UNCLASSIFIED | 0.000000 | 0.000000 | 0.000000 | 0 | 0 |

部分 issueCode 在本轮聚合标签中没有有效 pair，因此 Precision / Recall / F1 为 0，不代表模型错误，只代表该分类下没有可形成 pair 的评估样本。

## 6. 典型案例

当前固定 V2 预测结果与 Ground Truth 完全一致：

- 误合并案例：无；
- 漏合并案例：无；
- LLM 修正成功案例：本次未批量调用外部 LLM，因此无；
- LLM 错误案例：本次未批量调用外部 LLM，因此无。

## 7. 自动化测试结果

已执行：

```bash
cd backend
./mvnw -q -Dtest=RuleEventAggregatorTest,HybridEventAggregatorTest,EventAggregationEvaluationServiceTest,EventAggregationGroundTruthIsolationTest,ModelGatewayGreyZoneReviewServiceTest test
```

结果：通过。

覆盖点：

- 原规则聚合兼容；
- Embedding 关闭时不调用向量；
- Embedding 开启时作为评分特征参与；
- 高分候选不调用 LLM；
- 灰区候选才调用 LLM；
- LLM 低置信度不自动合并；
- LLM 非法 JSON 进入人工/降级；
- 离线 Pairwise 指标计算；
- 生产聚合包不引用 Ground Truth 表或 CSV 标签。

## 8. 运行方式

离线评估：

```bash
scripts/mock_data/evaluate_event_aggregation.py
```

默认无模型聚合：

```bash
EVENT_AGGREGATION_ENABLED=true \
EVENT_AGGREGATION_HYBRID_ENABLED=false \
./mvnw spring-boot:run -Dspring-boot.run.profiles=mock-local,event-aggregation
```

开启混合评分但不调用外部模型：

```bash
EVENT_AGGREGATION_ENABLED=true \
EVENT_AGGREGATION_HYBRID_ENABLED=true \
EVENT_AGGREGATION_EMBEDDING_ENABLED=false \
EVENT_AGGREGATION_LLM_REVIEW_ENABLED=false \
./mvnw spring-boot:run -Dspring-boot.run.profiles=mock-local,event-aggregation
```

开启 Embedding 需要同时配置 Spring AI Embedding：

```bash
RAG_ENABLED=true \
SPRING_AI_MODEL_EMBEDDING=openai \
EMBEDDING_BASE_URL=... \
EMBEDDING_API_KEY=... \
EMBEDDING_MODEL=... \
EVENT_AGGREGATION_EMBEDDING_ENABLED=true
```

开启 LLM 灰区复核需要配置 OpenAI-compatible 模型网关：

```bash
MODEL_ENABLED=true \
MODEL_BASE_URL=... \
MODEL_NAME=... \
MODEL_API_KEY=... \
EVENT_AGGREGATION_LLM_REVIEW_ENABLED=true
```

## 9. 结论

M3 第二阶段已经形成“规则为主、语义补充、灰区复核、人工兜底、Ground Truth 离线评估”的技术骨架。默认配置仍兼容无模型环境，生产聚合不会因为向量或 LLM 服务不可用而阻塞事件创建。

下一步建议：

1. 在隔离开发库执行一次开启 Hybrid 但关闭外部模型的真实聚合，检查 `event_semantic_match_audit` 记录完整性。
2. 在明确模型费用与超时控制后，小批量开启 Embedding，评估灰区数量变化。
3. 仅对灰区候选小批量开启 LLM，补充 LLM 修正成功/错误案例。
4. 将人工合并/拆分结果纳入独立评估集，不进入生产自动聚合链路。
