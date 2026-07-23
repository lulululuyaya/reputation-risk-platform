# M8 系统管理配置闭环 MVP

## 范围

复用业务分类、问题分类、组织部门、`issue_department_mapping`、`risk_rule_set` 等正式数据。`V9023` 只增加草稿与审计层，已发布正式配置不支持直接覆盖。

## API 与权限

- `GET /api/v1/admin/configuration/{BUSINESS_CATEGORY|ROUTING|RISK_RULE}`：当前正式配置。
- `POST /api/v1/admin/configuration/{type}/drafts`：仅系统管理员创建草稿。
- `POST /api/v1/admin/configuration/drafts/{code}/validate`：系统管理员或风险复核人员校验。
- `POST /api/v1/admin/configuration/drafts/{code}/publish`：仅管理人员发布已校验草稿。
- `POST /api/v1/admin/configuration/routing/simulate`：只读试算，不写 `routing_record`。
- `GET /api/v1/admin/configuration/audit-logs`：审计查询。

## 前端

开放 `/admin/business-categories`、`/admin/department-routing`、`/admin/rules`、`/admin/audit-logs`，均读取真实接口。系统管理员可创建草稿；其他角色只获得其权限范围内的操作入口。

## 已知限制

本次 MVP 已具备 JSON 草稿、来源哈希字段和版本审计；Excel 多工作表解析、冲突逐条人工消解 UI、以及将已发布草稿自动物化到各正式基础表仍需下一阶段按实际业务模板补齐。发布记录本身不会改变历史运行记录的规则版本。
