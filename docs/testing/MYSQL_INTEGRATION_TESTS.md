# 隔离 MySQL 数据库集成测试

数据库集成测试只允许连接下列本机测试库：

- `reputation_risk_it`：Spring Boot、Flyway、模拟数据导入、业务主数据、事务与分析持久化测试。
- `reputation_risk_it_incremental`：从 V4 升级至当前 Flyway 版本的测试。

测试启动前会验证 JDBC 主机是 `localhost` 或 `127.0.0.1`，且主库名必须精确为 `reputation_risk_it`。因此 `reputation_risk_dev` 不会被 Flyway、导入或测试 SQL 写入。

## 准备空测试库

在项目根目录执行。该脚本只会删除并重建两个上述测试库；不会接受其他库名。

```bash
set -a
source .env.local
set +a

export MYSQL_ADMIN_USERNAME=root
export MYSQL_ADMIN_PASSWORD='本机 MySQL 管理员密码'
export DB_IT_USERNAME="$MOCK_DB_USERNAME"
export DB_IT_PASSWORD="$MOCK_DB_PASSWORD"

bash ./scripts/db/prepare_mysql_integration_test_databases.sh
```

若本机管理员不是 `root`，替换 `MYSQL_ADMIN_USERNAME` 即可；测试应用连接仍必须使用非 root 账号。

## 环境变量与隔离预检

测试实际读取下列变量；不要把任何密码写入仓库、日志或报告：

- `MYSQL_ADMIN_USERNAME`、`MYSQL_ADMIN_PASSWORD`：仅供准备脚本删除并重建两个固定测试库；
- `DB_IT_USERNAME`、`DB_IT_PASSWORD`：测试应用的非 root 账号；
- `DB_IT_URL`：必须指向 `reputation_risk_it`；
- `DB_IT_INCREMENTAL_URL`：必须指向 `reputation_risk_it_incremental`；
- `RUN_DATABASE_INTEGRATION_TESTS=true`：显式解除测试跳过条件。

准备脚本只会执行 `DROP DATABASE` / `CREATE DATABASE` 于 `reputation_risk_it` 和 `reputation_risk_it_incremental`。执行前必须确认这两个名称不是开发库或生产库；绝不能把 `reputation_risk_dev`、生产库 URL 或 root 账号作为测试应用数据源。

准备完成后，在连接 `reputation_risk_it` 的 MySQL 会话内执行以下只读预检。输出的 `DATABASE()` 必须精确为 `reputation_risk_it`，且用户不能是 root：

```sql
SELECT DATABASE(), USER(), CURRENT_USER();
```

若准备脚本提示变量缺失，在本机终端设置变量后重试；不要用开发库替代测试库：

```bash
export MYSQL_ADMIN_USERNAME='本机管理员账号'
export MYSQL_ADMIN_PASSWORD='本机管理员密码'
export DB_IT_USERNAME='测试应用非 root 账号'
export DB_IT_PASSWORD='测试应用账号密码'
```

## 运行

```bash
cd backend
set -a
source ../.env.local
set +a

export DB_IT_URL='jdbc:mysql://127.0.0.1:3306/reputation_risk_it?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false'
export DB_IT_INCREMENTAL_URL='jdbc:mysql://127.0.0.1:3306/reputation_risk_it_incremental?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false'
export DB_IT_USERNAME="$MOCK_DB_USERNAME"
export DB_IT_PASSWORD="$MOCK_DB_PASSWORD"
export RUN_DATABASE_INTEGRATION_TESTS=true

./mvnw test -Dgroups=database
```

每次执行前都先运行准备脚本，确保 `reputation_risk_it` 是空库；Flyway 会由测试应用迁移至 `V9005`。

## 覆盖范围

- 空库 Flyway 迁移至 `V9005`，以及 V4 增量升级；
- 业务主数据、唯一约束和风险规则约束；
- 冻结模拟数据导入、重复导入幂等和非模拟哨兵数据保留；
- `content_analysis` 的 `SUCCESS`、`FALLBACK`、`FAILED` 审计状态、唯一键和规则/LLM 分离；
- M3-A 固定 Demo 清单的 `SUCCESS` 输入筛选、事件/PRIMARY_CONTENT 关系写入、运行审计和二次执行幂等；
- 数据库约束异常后的事务回滚；
- 与开发库的库名和主机隔离保护。

## 如何确认测试没有跳过

命令成功时，Surefire 会分别执行：

- `DatabaseMigrationIntegrationTests`：8 个数据库测试；
- `IncrementalFlywayMigrationIntegrationTests`：1 个数据库测试。

因此当前仓库共有 9 个可启用的数据库集成测试。M4-B3 的风险写入、dry-run、幂等复跑和新增快照追加版本验证包含在 M3 聚合集成测试中。普通 `./mvnw test` 中可能出现的第 10 个 skipped 是 `HttpModelGatewayProviderIntegrationTest`，它依赖外部模型 Provider，不属于数据库测试，也不应通过本测试流程启用。

若上述 9 个仍显示 skipped，检查 `RUN_DATABASE_INTEGRATION_TESTS`、两个 JDBC URL，以及 URL 是否分别精确包含 `reputation_risk_it` 和 `reputation_risk_it_incremental`。若 Flyway 显示校验失败，应先停止测试，核对迁移文件和测试库的 `flyway_schema_history`，不得通过连接开发库修复。
