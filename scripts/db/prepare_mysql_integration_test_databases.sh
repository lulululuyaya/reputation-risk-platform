#!/usr/bin/env bash
set -euo pipefail

# This script can only recreate the two dedicated local integration-test schemas.
# It never accepts a database name from the environment or command line.
: "${MYSQL_ADMIN_USERNAME:?Set MYSQL_ADMIN_USERNAME to a local MySQL administrator user}"
: "${MYSQL_ADMIN_PASSWORD:?Set MYSQL_ADMIN_PASSWORD for that local administrator user}"

readonly it_host="${MYSQL_HOST:-127.0.0.1}"
readonly it_port="${MYSQL_PORT:-3306}"
readonly app_username="${DB_IT_USERNAME:?Set DB_IT_USERNAME to the non-root application user}"
readonly app_password="${DB_IT_PASSWORD:?Set DB_IT_PASSWORD for that application user}"

if [[ "${app_username,,}" == "root" ]]; then
  echo "Refusing to grant the application connection to root." >&2
  exit 1
fi

if [[ ! "$app_username" =~ ^[A-Za-z0-9_]+$ ]]; then
  echo "DB_IT_USERNAME may contain only letters, digits, and underscores." >&2
  exit 1
fi

MYSQL_PWD="$MYSQL_ADMIN_PASSWORD" mysql --protocol=tcp -h "$it_host" -P "$it_port" -u "$MYSQL_ADMIN_USERNAME" <<SQL
DROP DATABASE IF EXISTS reputation_risk_it;
DROP DATABASE IF EXISTS reputation_risk_it_incremental;
CREATE DATABASE reputation_risk_it CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE reputation_risk_it_incremental CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
GRANT ALL PRIVILEGES ON reputation_risk_it.* TO '${app_username}'@'localhost';
GRANT ALL PRIVILEGES ON reputation_risk_it_incremental.* TO '${app_username}'@'localhost';
FLUSH PRIVILEGES;
SQL

echo "Prepared reputation_risk_it and reputation_risk_it_incremental on ${it_host}:${it_port}."
