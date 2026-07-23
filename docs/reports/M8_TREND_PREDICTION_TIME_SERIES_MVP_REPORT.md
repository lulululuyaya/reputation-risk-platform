# M8 舆情烈度趋势预测与时间序列 MVP

## 实现范围

复用 `metric_snapshot` 的历史互动值，按事件成员关系生成可重复覆盖的 `event_metric_hourly` 小时桶；规则引擎将小时序列写入不可覆盖的 `event_prediction_record` 预测版本。预测仅供研判，不改变事件状态、路由、工单或风险评估历史。

## 数据库与接口

Flyway `V9020__add_trend_prediction_time_series.sql` 为增量迁移：扩展快照来源/热榜字段，新增 `event_metric_hourly` 和 `event_prediction_record`，并添加事件+小时、预测查询索引及范围约束。

接口：

- `GET /api/v1/events/{eventCode}/metrics/timeline?from=&to=&granularity=HOUR`
- `GET /api/v1/events/{eventCode}/prediction/latest`
- `POST /api/v1/events/{eventCode}/prediction/recalculate`

重新计算仅限 `OPINION_ANALYST`、`RISK_REVIEWER`，并复用事件数据访问范围校验；执行会写事件操作审计。

## 规则说明

`TrendPredictionEngine` 使用评论、转发、热度增速/加速度、跨平台、媒体/KOL、负向比例与潜在风险等级的配置化权重。概率经过有界 Logistic 映射；置信度独立由点数、时间跨度、完整度、连续性及模拟数据降权计算。少于三个有效点、跨度不足或全静态时返回 `INSUFFICIENT_DATA` 且概率为空。

## 前端与数据

事件详情页的“传播趋势与烈度预测”只调用上述真实接口，展示折线、更新时间、趋势、概率、置信度、原因和数据不足原因；不展示内部 `is_simulated` 或 `data_version`。

V3 生成器已经为内容生成 3–6 个递增快照，并覆盖稳定、缓升、快升和二次发酵曲线；导入器以 `(content_id, snapshot_at)` 幂等。该 MVP 不宣称是以真实历史样本校准的生产预测模型。

## 验证

- 本地开发库已成功应用 V9020；原有表及数据未删除。
- 前端生产构建通过。
- 后端编译通过；完整 Maven 测试在受限沙箱中有两项既有 HTTP Server 测试因禁止绑定本地端口失败，非断言失败。

## 已知限制

当前演示快照为固定种子模拟数据，尚未接入供应商实时采集，也未提供已派单事件的自动业务动作。定时任务只聚合/预测未关闭事件，`OBSERVING` 会继续参与。
