# M4 V2 正式风险评估补跑与展示校正

**执行时间：** 2026-07-22 13:30（固定 `assessmentTime`）  
**数据版本：** `SUNFLOWER_MOCK_DATA_V2`  
**评估键 / 规则版本：** `event-risk-baseline-v1` / `event-risk-rule-v1`

## 校正原因

原 Dashboard 展示的是 `public_opinion_event` 的 M3 聚合摘要风险。M4 评估记录为空时，正向活动和已妥善处理的感谢内容会因事件聚合摘要而显示为中风险；同时，旧 M4 候选公式会将热度、成员数、平台覆盖和发布者影响力直接作为风险因子，可能让正向高热度内容被推高。

本次加入语义处置门：只有负向情感或标准风险类型在选中成员分析中达到加权 40% 覆盖，传播和影响力才可以放大风险。LLM 成功分析权重为 1.0，规则兜底权重为 0.60。未达门槛时，事件标记为 `NON_DISPOSAL_POSITIVE_OR_IRRELEVANT_CONTENT`，当前和潜在风险保持 LOW。

## 实机验证

在写入前执行固定时点 dry-run：24 个事件全部可评估，无失败、无跳过。

定向样本结果：

| 事件 | 当前风险 | 潜在风险 |
| --- | --- | --- |
| `EVT-0215NY607ZWVV` 太阳花信用卡发布正向权益活动 | LOW | LOW |
| `EVT-0215NY607ZWVW` 客服妥善处理后用户主动发布感谢内容 | LOW | LOW |
| `EVT-0215NY607ZWVT` 虚假代办协商还款广告 | HIGH | CRITICAL |
| `EVT-0215NY607ZWVR` 低热度帖子附有信息泄露证据 | CRITICAL | HIGH |

正式写入：24 条 `event_risk_assessment` 均创建成功。以相同输入和评估时点复跑后为 `ALREADY_EXISTS=24`，未新增版本。

正式风险分布：

| 维度 | 分布 |
| --- | --- |
| 当前风险 | LOW 13、HIGH 9、CRITICAL 2 |
| 潜在风险 | LOW 16、MEDIUM 1、HIGH 5、CRITICAL 2 |
| 趋势 | INSUFFICIENT_DATA 24 |

## 展示语义

事件列表和 Dashboard 查询优先读取最新 `event_risk_assessment`（仅 `SUCCESS` / `PARTIAL`），并同时展示当前与潜在风险。未有正式记录时明确标记 `AGGREGATION_SUMMARY`，不得将 M3 摘要伪装为 M4 风险结论。

## 已知限制

- 所有 V2 事件当前缺少足够时间点，趋势均为 `INSUFFICIENT_DATA`；不应解读为稳定或未扩散。
- 这是工程候选规则，仍需在独立离线评估和人工业务确认后校准阈值；未使用 Ground Truth 参与生产评分。
