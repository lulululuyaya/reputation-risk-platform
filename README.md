# 高烈度舆情智能巡航引擎

太阳花银行信用卡舆情监测原型项目。

当前演示数据基线为 `SUNFLOWER_MOCK_DATA_V2`。普通启动不会重新导入模拟数据；已有本地开发库只会执行追加式 Flyway 迁移。

## 目录

- `backend/`：模块化单体后端工程。
- `docs/`：项目总体设计与模拟数据规范；字段契约以 [DATA_CONTRACT_V1.md](docs/specs/DATA_CONTRACT_V1.md) 为准。
- `scripts/mock_data/`：唯一模拟数据生成、校验与 Python 测试流程。
- `data/mock/`：已校验的 V2 CSV、manifest 和 README。

## 当前技术基线

- Java 21
- Spring Boot 3.x
- Maven

阶段 B 已加入 MyBatis、MySQL 和 Flyway 的工程配置。默认 `no-db` 模式不连接数据库；本地 MySQL 运行方式见 [backend/README.md](backend/README.md)。模拟数据使用 `generate_mock_opinion_data.py → data/mock/*.csv → validate_mock_opinion_data.py → Python 单元测试`，详情见 [data/mock/README.md](data/mock/README.md)。

## Demo Fast Track（M5 + M6）

稳定演示事件为 `EVT-0215NY607ZWV6`。以真实接口模式进入 `/events/EVT-0215NY607ZWV6` 后，可依次提交人工复核、生成并确认 Demo 部门路由、创建和推进工单、进入观察、关闭或重开，并在页面底部查看持久化时间线。

Demo 路由部门和默认工单均标记为 `DEMO_BASELINE`，不是正式银行部门决策。风险展示明确标记为模型辅助或工程验证结果；不会读取或展示 Ground Truth。

第二阶段在真实模式（`VITE_API_MODE=real`）补齐了建议的演示顺序：

`Dashboard → 事件列表 → 事件详情 → 工单中心 → 完成工单并生成知识候选 → 知识中心查看候选`

工单和知识候选均从本地 MySQL 读取，外部页面只展示 `EVT-*`、`WO-*` 与 `KC-*` 公共编号。知识候选均为未审核 Demo 草稿，不是正式银行案例或 SOP。详见 [第二阶段报告](docs/reports/DEMO_FAST_TRACK_WORK_ORDER_KNOWLEDGE_CANDIDATE_REPORT.md)。

## M6.5 知识治理 MVP

## 舆情风险日报

系统支持按前一自然日生成结构化舆情风险日报、模型辅助文字或模板降级草稿，并由服务端固定模板生成可下载 PDF。任务默认关闭，配置、权限、幂等与字体要求见 [日报功能文档](docs/reports/DAILY_RISK_REPORT.md)。当前不会自动发送邮件或发布报告。

真实模式的演示路径扩展为：

`Dashboard → 工单完成 → 生成知识候选 → 编辑候选 → 提交审核 → 审核发布案例 → 提炼并发布 SOP → 知识检索 → 事件知识辅助`

已发布案例和当前有效 SOP 才进入 MySQL 结构化字段与关键词检索；该检索不是向量语义检索。所有知识均为 Demo 知识、非真实银行正式制度。详见 [M6.5 报告](docs/reports/M6_5_KNOWLEDGE_GOVERNANCE_MVP_REPORT.md)。

## M7-B Spring AI 向量检索 MVP

演示流程为：`发布 CASE/SOP → 重建向量索引 → 知识语义检索 → 事件知识辅助 → VectorStore 不可用时自动降级 MySQL 检索`。MySQL 始终是知识唯一事实源；`SimpleVectorStore` 仅为可重建、非生产的 Demo 召回层。真实 embedding 启动配置、重建步骤和迁移路线见 [M7-B 报告](docs/reports/M7_SPRING_AI_VECTOR_RETRIEVAL_MVP_REPORT.md)。

## M7-C AI 处置建议

事件详情可按以下流程演示：`人工复核 → 路由确认 → 知识检索 → 生成 AI 处置建议 → 查看 CASE/SOP 依据 → 选择动作 → 复制为工单/处置计划草稿 → 人工确认创建工单`。建议默认是模板降级或模型辅助结果，始终待人工确认；不会自动执行或对外发布。详见 [M7-C 报告](docs/reports/M7_C_HANDLING_RECOMMENDATION_AGENT_MVP_REPORT.md)。

## M7-D 四 Agent 逻辑研判

在事件详情点击“启动四Agent研判”：`情感研判 → 诉求提取 → 风险识别 → 处置建议 → 查看 CASE/SOP → 采用建议形成 PLAN 草稿 → 人工创建工单`。四项是可追溯的事件级逻辑 Agent，当前 Demo 默认展示安全降级结果并标记为工程验证，不会重写 M2/M4、路由或工单历史。详见 [M7-D 报告](docs/reports/M7_D_MULTI_AGENT_ORCHESTRATION_MVP_REPORT.md)。

## M7-E 四 Agent 真实模型与运行观测

在安全注入 `MULTI_AGENT_MODEL_*` 后，以 `local,multi-agent` 启动；先打开 Dashboard 的“多Agent运行中心”，再进入 `EVT-0215NY607ZWV6`，点击“真实模型重新研判”并确认成本。页面展示四项 MODEL/FALLBACK 轨迹、CASE/SOP 引用和处置建议；再点“安全降级演示”可生成不调用 Provider 的对照版本。所有运行历史保留且不会覆盖风险、路由或工单。配置、接口及验收限制见 [M7-E 报告](docs/reports/M7_E_MULTI_AGENT_REAL_MODEL_DEMO_REPORT.md)。
