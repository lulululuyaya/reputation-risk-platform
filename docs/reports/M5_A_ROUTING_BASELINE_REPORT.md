# M5-A 部门路由配置与引擎基线报告

## 范围与结论

M5-A 完成了可版本化、可审计的部门路由配置模型和纯 Java 决策引擎。本轮没有执行实库业务验收、没有创建 routing_record、没有改变事件状态，也没有读取 Ground Truth。

当前没有可用的《业务分类映射.xlsx》，因此没有导入或启用任何真实部门职责。该限制是有意保守的：历史 V3 演示映射在 V5 已被禁用，不能被 M5-A 擅自恢复。

## 数据模型

- 复用 `organization_unit`：唯一的部门代码来源。
- 复用并扩展 `issue_department_mapping`：增加 `routing_rule_set_id`、`priority`、`rule_source`、`source_reference`；继续支持 `PRIMARY`、`ASSIST`、`CONDITIONAL`。
- 新增 `routing_rule_set`：独立于 M4 评分规则集，提供版本、状态、生效窗口、来源和变更原因。
- 新增 `escalation_rule`：支持风险、敏感标签、跨平台、媒体、KOL 条件，并以配置的部门为目标。动作仅允许 `ADD_ASSIST`、`ADD_CONDITIONAL`、`REQUIRE_MANUAL_REVIEW`。

所有新主键均为应用层 Snowflake `BIGINT`；对外审计标识使用 `public_id`。外键保持 `RESTRICT`，不引入级联删除。

## 初始化数据与数量

| 项目 | 本轮导入/启用数量 | 说明 |
| --- | ---: | --- |
| 已确认部门 | 0 | Excel 未提供，未虚构部门职责 |
| 已确认 issueCode 路由映射 | 0 | 现有 BIZ-1 issueCode 未有已确认路由 |
| PRIMARY 映射 | 0 | 待业务资料确认 |
| ASSIST 映射 | 0 | 待业务资料确认 |
| CONDITIONAL 映射 | 0 | 待业务资料确认 |
| escalation_rule | 0 | 仅创建配置结构，未设置真实目标部门 |

现有 V5 BIZ-1 标准 issueCode 候选为 `REPAYMENT_POLICY_DISPUTE` 与 `REPAYMENT_CHANNEL_FAILURE`；它们不因本报告而获得默认部门。

## 路由原则与人工确认

- 部门仅能来自数据库配置中启用的 `organization_unit`。
- 无 issueCode、无启用主责映射或多个主责冲突时，主责为空并要求人工确认。
- `HIGH` / `CRITICAL` 的当前或潜在风险、低于 0.70 的置信度、或 `analysisFallback=true` 均强制人工确认。
- 敏感标签、跨平台、媒体和 KOL 只会命中配置化升级规则；引擎不会硬编码部门名称。
- 升级部门、固定协同和条件协同均按优先级稳定排序和去重。
- Canonical JSON + SHA-256 生成输入指纹；同输入与同规则版本得到相同结果。

## Excel 转换与冲突

详见 [M5_A_BUSINESS_MAPPING_RECONCILIATION.md](../mappings/M5_A_BUSINESS_MAPPING_RECONCILIATION.md)。Excel 缺失是本轮唯一的映射数据阻塞项；没有静默覆盖或重新启用历史演示种子。

## 当前集成边界

当前 M2 V2 的 issueCode 覆盖率为 0，因此 M5-A 不以真实 LLM 结果证明路由正确性。单元测试使用明确构造的标准 issueCode 和内存配置；M5-A 不读取 `mock_ground_truth`。

## M5-B 建议拆分

1. 导入经业务确认的 Excel，生成独立且可复跑的 `routing_rule_set`、映射与升级规则迁移数据。
2. 在隔离 MySQL 运行 V9008 的空库/增量迁移与 Mapper 集成测试。
3. 从 M4 风险评估和 M2 标准 issueCode 装配事件输入，执行只读路由预览。
4. 单独设计 append-only `routing_record`、人工确认和审计状态机；不与本轮混合。
