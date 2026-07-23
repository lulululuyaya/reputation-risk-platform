# Agent Analysis V1 离线评估报告

- 数据版本：SUNFLOWER_MOCK_DATA_V1
- 分析版本：agent-analysis-v1
- 分析来源：AGENT
- 规则来源：DEMO_BASELINE（仅用于当前 Demo，非正式业务评级）
- 样本数：600
- 模型来源分布：{FALLBACK=195, agent-model=2, analysis-agent=2, analysis-agent-model=1, analysis-model=2, claude=1, content-analysis-agent=163, content-analysis-agent-v1=1, content-analysis-llm=2, content-analysis-model=20, content-analysis-model-v1=1, credit-card-content-analysis-model=1, credit-card-ou-analysis-model=1, credit-risk-analyzer=1, default-model=4, generic-content-analysis-model=1, gpt-4=9, gpt-4o=12, llm-analyzer=1, mock-llm=1, mock-model=31, model-unknown=2, openai=1, openai-gpt-4=1, openai/gpt-4o=1, provider-model=124, rule-based-agent=1, simulated-model=1, sunflower-credit-card-analysis-agent=1, unknown=5, unknown-model=10, unspecified-model=1}

## 运行真实性标注

本报告仅评估已持久化的 Agent 结果；模型运行来源以上方分布为准。

## 相关性

- 正类定义：`relevant=true`（`RELEVANT`）
- TP：395
- FP：0
- TN：60
- FN：145

## 指标

- relevance_accuracy：0.7583
- relevance_precision：1.0
- relevance_recall：0.7315
- relevance_f1：0.8449
- sentiment_macro_f1：0.1793
- content_type_macro_f1：0.2834
- business_category_macro_f1：0.013
- current_risk_macro_f1：0.1625
- potential_risk_macro_f1：0.1514

## issueCode 与降级审计

- issueCode 候选覆盖率：0.0
- Fallback 比例：0.325
- 无效候选正文比例：0.03
- Fallback 正文数：195
- 含无效候选正文数：18

## Rule 与 Agent 对比

- Rule relevance_accuracy：0.4267
- Rule relevance_precision：0.9804
- Rule relevance_recall：0.3704
- Rule relevance_f1：0.5376
- Rule sentiment_macro_f1：0.5589
- Rule content_type_macro_f1：0.4291
- Rule business_category_macro_f1：0.2778
- Rule current_risk_macro_f1：0.2436
- Rule potential_risk_macro_f1：0.241
- Agent relevance_accuracy：0.7583
- Agent relevance_precision：1.0
- Agent relevance_recall：0.7315
- Agent relevance_f1：0.8449
- Agent sentiment_macro_f1：0.1793
- Agent content_type_macro_f1：0.2834
- Agent business_category_macro_f1：0.013
- Agent current_risk_macro_f1：0.1625
- Agent potential_risk_macro_f1：0.1514

Rule 与 Agent 分别使用 `rule-analysis-v1`、`agent-analysis-v1` 保存；双方不覆盖。
