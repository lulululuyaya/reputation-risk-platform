# M8 工单派发站内消息 MVP 报告

## 范围

本阶段只实现工单首次派发、重新派发、当前用户未读消息及顶部“消息”入口；未实现到期/超时提醒、SLA 扫描、定时任务、自动升级或改派、邮件短信、企业微信、WebSocket、MQ。

## 数据库

- 新增 Flyway `V9022__create_work_order_notifications.sql`（当前版本 `V9021` 顺延）。
- 新增 `notification_message`：公共 `NT-*` 编号、两种通知类型、正文、工单 `WO-*`、路由、来源动作、唯一 `dedup_key`。
- 新增 `notification_recipient`：每个接收人的独立已读状态、已读时间及更新时间；`notification_id + recipient_user_id` 唯一，并关联用户和消息。
- 未增加 `dueAt`、SLA 或扫描表，也未执行数据库迁移。

## 触发与接收人

- `DemoWorkflowService#createWorkOrder` 在工单写入成功的同一事务中生成 `WORK_ORDER_ASSIGNED`。
- `POST /api/v1/work-orders/{workOrderId}/reassign` 在主责部门或经办人变化并成功写入后生成 `WORK_ORDER_REASSIGNED`。
- 指定经办人时仅通知该启用用户；仅指定部门时通知该部门启用且具备业务处理角色的用户。
- `SYSTEM_ADMIN`、`TECHNICAL_READONLY` 排除；不因普通派发自动通知 `MANAGER`；消保/品牌公关仅在其本人或所属部门成为接收范围时收到。
- `dedup_key` 与数据库唯一约束保证事务重试不重复生成消息；消息正文只包含公共编号、简要标题/类型、部门和处理提示。

## API

- `GET /api/v1/notifications/unread-count`
- `GET /api/v1/notifications/recent?limit=8`
- `GET /api/v1/notifications`（全部/未读/已读分页）
- `PATCH /api/v1/notifications/{notificationCode}/read`
- `POST /api/v1/notifications/read-all`

所有查询和写操作均从当前 JWT 用户上下文取得接收人；标记他人消息返回不存在/无权限，重复标记本人消息幂等；全部已读只更新当前用户的接收记录。

## 前端

- 顶部保留文字“消息”，原图标替换为铃铛；铃铛和文字为单一可点击入口，不改变帮助和头像区域结构。
- 未读数 0 不显示，1—99 显示数量，超过 99 显示 `99+`；接口失败不伪造数量。
- 消息面板显示最近 8 条、全部/未读、未读圆点、标题、摘要、时间、全部已读和“查看全部消息”。
- 新增 `/notifications` 页面，支持全部/未读/已读、派发/重新派发展示、分页、空状态和错误状态。
- 点击消息先标记已读再跳转 `targetRoute`，工单页面继续执行既有资源级权限校验，不自动接单或改变状态。
- Real 模式仅调用真实 API；Mock 模式提供同 DTO 的 MSW 处理器。页面首次加载、每 60 秒及重新获得焦点时刷新未读数。

## 验证

- 本地 MySQL `reputation_risk_dev` 已由 local Profile 启动校验，Flyway 历史为 `9022`（rank 29）→ `9023`（rank 30），均成功；未启用 out-of-order，也无需重编号。
- 后端：`./mvnw -q test` 通过。
- 前端：`npm test -- --run` 全部通过（12 个测试文件、46 个测试）；`navigation.test.ts` 已改为断言四个正式系统管理入口及其路由。
- 前端生产构建：`npm run build` 通过。
- Real 模式实测：创建 `WO-021JCD3MR0000` 生成 `NT-021JCD3NG0000` 并通知 `USR-LOCAL-SERVICE-001`；部门工单 `WO-021JCNQT00000` 首次通知 `USR-LOCAL-CUSTOMER-OPS-001`，重新派发生成 `NT-021JCQDJC0000` 并只通知 `USR-LOCAL-OPERATIONS-001`。重试返回状态不允许且未新增通知；未读数由 1 变为 0；他人标记返回 404；工单仍为 `ASSIGNED`，资源权限继续返回 403/200；孤立消息和接收记录均为 0。

## 当前限制

本 MVP 未实现任何到期、超时、SLA、dueAt、扫描或外部渠道通知能力；数据库需在后端以 `local` Profile 启动时由 Flyway 按部署流程应用 `V9022`。
