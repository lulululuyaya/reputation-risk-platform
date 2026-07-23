# 太阳花银行信用卡舆情本地开发数据 V2

本目录由 `scripts/mock_data/generate_mock_opinion_data.py` 确定性生成，仅用于本地开发和验收；不对应真实用户、投诉、账户、交易或银行账号。

```bash
python3 scripts/mock_data/generate_mock_opinion_data.py --config scripts/mock_data/stage_c_foundation.properties.example --output-dir data/mock --replace --verify-repeatability
python3 scripts/mock_data/validate_mock_opinion_data.py
cd backend && MOCK_DB_URL='jdbc:mysql://localhost:3306/reputation_risk_dev?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false' MOCK_DB_USERNAME=reputation_risk MOCK_DB_PASSWORD='本地密码' MOCK_IMPORT_ENABLED=true MOCK_DATA_DIR=../data/mock ./mvnw spring-boot:run -Dspring-boot.run.profiles=local,mock-local,mock-import
```

输出为 UTF-8（无 BOM）、RFC 4180、CRLF CSV：`source_platform.csv`、`source_account.csv`、`raw_public_opinion.csv`、`public_opinion_comment.csv`、`metric_snapshot.csv`、`public_opinion_event.csv`、`event_content_relation.csv`、`content_propagation_relation.csv`、`simulation_ground_truth.csv` 和 `manifest.properties`。

`data_version` 是可复现批次业务码，默认 `SUNFLOWER_MOCK_DATA_V2`。动态资源使用 Snowflake 派生的公共编号（如 `OPN-{PLATFORM}-{Base32}`），CSV 跨文件关联使用这些编号；平台原始来源业务键仍保存在 `source_account_id`、`source_content_id` 和 `source_comment_id`。`simulation_ground_truth.csv` 仅可导入隔离 `mock-local` 数据库的 `mock_ground_truth` 表，用于只读演示和评估；绝不写入 `content_analysis` 或作为模型输入。`manifest.properties` 记录每个 CSV 的数量、SHA-256、事件覆盖和快照曲线统计。

V2 仅包含文本正文、评论、发布者、平台、事件关系和互动指标快照，不包含图片、视频、音频、附件和 OCR 数据。
