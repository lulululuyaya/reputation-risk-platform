# M8：舆情事件人工拆分与人工合并 MVP 报告

## 实现范围

- 新增 `/api/v1/events/{eventCode}/split/preview`、`/split`、`/api/v1/events/merge/preview`、`/merge`。
- 拆分移动选中的 `PRIMARY_CONTENT` 关系到新的 `EVT-*` 事件；合并移动来源事件关系到保留事件，并按 `(event_id, content_id, relation_type_code)` 去重。
- 合并来源事件仅置为 `is_active=0` 与 `merged_into_event_id`，不会删除事件或历史风险评估。默认事件列表排除非活动事件；按原编号读取会返回合并目标。
- 每次执行在同一事务中锁定相关事件、校验既有 `version`、重算代表内容/摘要/分类/风险字段、调用既有事件风险评估服务追加风险版本，并写入调整记录和事件操作日志。

## 权限矩阵

| 角色 | LOW/MEDIUM 早期事件 | HIGH/CRITICAL 早期事件 |
| --- | --- | --- |
| `OPINION_ANALYST` | 允许 | 403，要求风险复核人员 |
| `RISK_REVIEWER` | 允许 | 允许 |
| 其他角色（含管理员） | 403 | 403 |

所有相关事件还会逐个调用现有 `LocalAuthorizationPolicy` 校验资源访问范围。

## 数据模型与迁移

迁移：`V9019__add_event_manual_adjustment.sql`。

- `public_opinion_event`：新增 `is_active`、`merged_into_event_id`；并复用已有 `version` 作为事件乐观锁版本，未另行复制同义字段。
- `event_adjustment_record`：使用 `EAR-*` 公共编号，JSON 字段仅保存公共事件/内容编号和摘要审计快照；`idempotency_key` 唯一。

迁移不改写既有迁移、不删除数据，且未执行任何实际数据库迁移。

## 状态与下游限制

仅 `NEW`、`ANALYZED`、`REVIEW` 可操作。确认路由、工单、知识候选或已发布案例会返回 409；不迁移下游业务数据。来源事件关系通过审计记录保留此次调整的公共编号证据。

## 前端

事件详情页的“事件纠正”区域只根据后端 `allowedActions` 显示操作按钮。拆分/合并均先预览、显示冲突及风险提示、要求原因并二次确认；成功后刷新详情，并给出目标或新事件链接。已合并事件会显示跳转入口和调整审计记录。

## 验证结果

- 后端编译：`mvn test -q -DskipTests` 通过。
- 前端测试：`npm test -- --run` 通过（6 文件、31 用例）。
- 前端生产构建：`npm run build` 通过。
- 全量后端测试：业务测试通过，但现有 `HttpModelGatewayTest` 的 2 个用例在受限沙箱中创建本地 HTTP Server 时被系统拒绝（`SocketException: Operation not permitted`）；与本次改动无关。
- Flyway：已完成迁移脚本静态检查；当前会话未获可连接的干净 MySQL/已有开发库配置，故未执行迁移验证。

## 已知限制与后续扩展

- 该 MVP 不处理已派单事件，也不迁移反馈、案例或 SOP。
- 后续应增加审批申请实体：固定成员快照、目标事件、影响评估、各下游对象迁移策略、双人复核和可恢复的审批状态；审批通过后才执行同一事务内的成员迁移。
