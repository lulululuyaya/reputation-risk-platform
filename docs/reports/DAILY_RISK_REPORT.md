# 舆情风险日报

日报按 `Asia/Shanghai` 的前一自然日 `[00:00, 次日00:00)` 汇总已持久化的原始内容、事件、风险状态、人工复核、确认路由、工单和观察记录，保存结构化快照与管理文字草稿。默认调度为每天 07:30，但 `DAILY_REPORT_ENABLED` 默认关闭，须在数据库环境显式开启；测试环境不会注册任务。

## 配置

- `DAILY_REPORT_ENABLED`、`DAILY_REPORT_CRON`、`DAILY_REPORT_ZONE`
- `DAILY_REPORT_MODEL_ENABLED`、`DAILY_REPORT_KEY_EVENT_LIMIT`、`DAILY_REPORT_RECOMMENDATION_LIMIT`
- `DAILY_REPORT_EARLIEST_DATE`
- `DAILY_REPORT_PDF_ENABLED`、`DAILY_REPORT_PDF_DIRECTORY`
- `DAILY_REPORT_PDF_FONT_PATH`：必须指向部署方确认授权且覆盖中文的 TTF/OTF 字体。仓库不附带来源不明字体；未配置时日报仍成功，PDF 记录 `PDF_FONT_UNAVAILABLE`。

模型只接收确定性快照并返回限定 JSON 字段，不查询数据库。模型关闭、不可用或响应非法时使用确定性模板，状态为 `GENERATED_WITH_FALLBACK`。固定服务端 HTML 模板通过 OpenHTMLtoPDF 生成 PDF，先写临时文件再原子替换；PDF 失败不影响日报。

Flyway `V9024` 新增 `daily_report` 和 `daily_report_generation_audit`。日期唯一约束、事务和冲突后读取共同保证幂等；人工重生成保留公开编号。系统未提供真实 `dueAt`/SLA，因此不统计超时或即将到期。

全行日报只允许具有 `GLOBAL` 数据范围的 `OPINION_ANALYST`、`RISK_REVIEWER`、`MANAGER`、`SYSTEM_ADMIN` 查看；生成、日报重生成和 PDF 重生成仅限全局 `MANAGER`、`SYSTEM_ADMIN`。接口位于 `/api/v1/reports/daily`，包含列表、按编号/日期详情、补生成、重生成、PDF 下载和 PDF 重生成。

本功能不会发送邮件，不会自动发布或审批报告，不会修改事件/工单状态。模型内容始终是辅助草稿。

验证命令：`cd backend && ./mvnw test && ./mvnw verify`，以及 `cd frontend && npm test && npm run build`。Flyway 迁移只应由获准的隔离或本地数据库启动流程执行。
