# M5-A 业务分类映射资料对账清单

## 输入状态

任务说明指定《业务分类映射.xlsx》为部门与业务分类映射的重要输入。但本仓库工作区未包含 `.xlsx` / `.xls` 文件，故本轮没有从 Excel 导入、猜测或启用任何部门职责。

## 已知仓库基线

| 来源 | 状态 | M5-A 处理 |
| --- | --- | --- |
| V3 的 organization_unit、issue_definition、issue_department_mapping 演示种子 | V5 已显式禁用 | 保持禁用，不作为路由生产配置 |
| V5 的 BIZ-1 issueCode | `REPAYMENT_POLICY_DISPUTE`、`REPAYMENT_CHANNEL_FAILURE` | 保留为标准 issueCode 候选；未配置部门路由 |
| `risk_rule_set` | M4 风险评分配置 | 不复用为路由版本，避免语义混淆 |
| 《业务分类映射.xlsx》 | 未提供 | 阻塞确认部门、主责/协同关系和业务确认来源 |

## 待确认后转换规则

1. 仅导入 Excel 中明确列出的 `issue_code`、`department_code`、关系类型和确认状态。
2. 部门必须先存在于 `organization_unit` 且为启用状态；不得通过名称推断或临时创建职责。
3. 每个确认版本创建一个 `routing_rule_set`；启用映射必须关联该规则集，并填 `BUSINESS_CONFIRMED` 与 Excel 版本/页签来源。
4. Excel 与已存在启用映射冲突时，生成冲突行清单并要求业务确认；不得在迁移中静默覆盖。
5. 无部门、无主责关系、模糊责任边界的行维持未导入状态，并在路由时触发人工确认。
