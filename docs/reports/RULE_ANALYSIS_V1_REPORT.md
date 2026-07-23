# Rule Analysis V1 离线评估报告

- 数据版本：SUNFLOWER_MOCK_DATA_V1
- 分析版本：rule-analysis-v1
- 规则集：DEMO_BASELINE_RISK v1
- 规则来源：DEMO_BASELINE（仅用于当前 Demo，尚未经过业务部门正式确认）
- 样本数：600
- issueCode 覆盖数：42
- 未输出 issueCode：558

## 相关性审计

- 正类定义：`relevant=true`（`RELEVANT`）
- Ground Truth 对齐数：600
- Rule 分析对齐数：600
- JOIN 对齐数：600
- TP：200
- FP：4
- TN：56
- FN：340

## 相关性预测分布

- IRRELEVANT：396
- RELEVANT：204

## 指标

- relevance_accuracy：0.4267
- relevance_precision：0.9804
- relevance_recall：0.3704
- relevance_f1：0.5376
- sentiment_macro_f1：0.5589
- content_type_macro_f1：0.4291
- business_category_macro_f1：0.2778
- current_risk_macro_f1：0.2436
- potential_risk_macro_f1：0.241
- current_risk_accuracy：0.4817
- potential_risk_accuracy：0.47
- manual_review_accuracy：0.6017
- issue_code_coverage：0.07
- unresolved_rate：0.93

## 当前风险混淆矩阵

- CRITICAL -> CRITICAL：2
- CRITICAL -> HIGH：1
- CRITICAL -> LOW：12
- CRITICAL -> MEDIUM：1
- HIGH -> CRITICAL：3
- HIGH -> HIGH：4
- HIGH -> LOW：62
- HIGH -> MEDIUM：2
- LOW -> CRITICAL：32
- LOW -> HIGH：35
- LOW -> LOW：263
- LOW -> MEDIUM：29
- MEDIUM -> CRITICAL：9
- MEDIUM -> HIGH：14
- MEDIUM -> LOW：111
- MEDIUM -> MEDIUM：20

## 主要限制

规则仅使用关键词、受控正则和指标增长，不读取 Ground Truth；未确认 issueCode 与部门映射保持为空。
