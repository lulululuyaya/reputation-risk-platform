# 模拟数据 V3 生成规范

生成器以固定的默认批次 `SUNFLOWER_MOCK_DATA_V3`、种子 `20260720`、基准时间 `2026-07-22 12:00:00` 生成确定性的太阳花银行／太阳花信用卡虚构数据。配置可覆写批次或种子；相同配置必须生成字节完全一致的所有输出文件。

`stage_c_foundation.py` 是确定性配置、平台字典与冻结枚举的公共基础；生成器覆盖正文、评论、事件、指标与 Ground Truth。动态 CSV 使用 `is_simulated=1` 和 `data_version` 仅做内部溯源与隔离，业务页面不得展示这两个字段。CSV 只使用业务编号：账号为 `source_account_id`，正文为 `content_id`，评论为 `comment_id`，事件为 `event_code`；不输出数据库 BIGINT 主键。导入层以 `ingestion_batch.batch_code` 记录审计状态，并按平台码、来源业务键完成内部外键映射；不创建 `simulation_batch`。

V3 生成 600 条正文、24 个事件、385 条事件正文关系和 2,385 条指标快照。标准答案文件为 `simulation_ground_truth.csv`，包含相关性、情感、立场、主业务分类、风险、处置、聚合、未聚合原因、传播曲线和标注依据；它只写入隔离的 `mock_ground_truth`，不得进入模型输入或 `content_analysis`。

内容类型使用冻结代码：`USER_POST`、`NEWS_REPORT`、`COMPLAINT_RECORD`、`QUESTION_ANSWER`、`GENERAL_DISCUSSION`、`MARKETING_PROMOTION`、`OFFICIAL_RESPONSE`。投诉受理记录固定为 `COMPLAINT_RECORD`，无关内容固定为 `GENERAL_DISCUSSION` 且不相关；营销代码只描述真实营销样本。主业务分类只允许使用 V1 冻结字典，生成器不会临时创建代码。

普通内容有三条快照；重点风险内容有四至六条快照。时间严格递增、不得早于正文发布时间，累计互动数非负且非递减；`share_count` 和 `repost_count` 分别生成，V3 不生成修正场景（`correction_flag=0`）。曲线覆盖稳定、缓慢增长、快速增长和二次发酵。

V3 仅包含文本正文、评论、发布者、平台、事件关系和互动指标快照，不包含图片、视频、音频、附件和 OCR 数据。生成器不访问网络，URL 仅使用 `.example`，并校验真实银行名称与敏感个人信息模式。生成后 CSV 与导入后数据库都会扫描业务可见字段，拦截“模拟/样本”等元文本、“不对应真实”声明，以及带编号的“记录/评论/受理”、`CASE-*`、`COMMENT-*` 等模板痕迹；技术主键和关联键不参与这项可见文本扫描。
