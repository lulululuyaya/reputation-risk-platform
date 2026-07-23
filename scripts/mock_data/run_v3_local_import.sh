#!/usr/bin/env bash
# Runs only in a developer-owned local database.  It deliberately reads the
# password from the caller's environment; no password is written to disk.
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
DATA_DIR="$PROJECT_ROOT/data/mock"
DATA_VERSION="SUNFLOWER_MOCK_DATA_V3"
DB_NAME="reputation_risk_dev"
DB_USER="reputation_risk_app"
LOGIN_PATH="${MYSQL_LOGIN_PATH:-reputation-risk-dev}"
JDBC_URL="${MOCK_DB_URL:-jdbc:mysql://127.0.0.1:3306/${DB_NAME}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai}"

if [[ -z "${DB_PASSWORD:-}" ]]; then
  echo "DB_PASSWORD is required in the terminal that starts this script." >&2
  exit 2
fi

read -r actual_database actual_user unrelated_failed_migrations < <(
  mysql --login-path="$LOGIN_PATH" --database="$DB_NAME" --batch --raw --skip-column-names \
    --execute="SELECT DATABASE(), CURRENT_USER(), (SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0 AND version <> '9006');"
)

if [[ "$actual_database" != "$DB_NAME" || "$actual_user" != "${DB_USER}@localhost" || "$unrelated_failed_migrations" != "0" ]]; then
  echo "Preflight failed: database=$actual_database user=$actual_user unrelatedFailedMigrations=$unrelated_failed_migrations" >&2
  exit 3
fi

python3 "$PROJECT_ROOT/scripts/mock_data/generate_mock_opinion_data.py" \
    --output-dir "$DATA_DIR" --replace --verify-repeatability
python3 "$PROJECT_ROOT/scripts/mock_data/validate_mock_opinion_data.py" --output-dir "$DATA_DIR"

run_import() {
  local reset_existing="$1"
  (
    cd "$PROJECT_ROOT/backend"
    SPRING_PROFILES_ACTIVE="mock-local,mock-import" \
    MOCK_DB_URL="$JDBC_URL" \
    MOCK_DB_USERNAME="$DB_USER" \
    MOCK_DB_PASSWORD="$DB_PASSWORD" \
    MOCK_IMPORT_ENABLED=true \
    MOCK_IMPORT_RESET_EXISTING_SIMULATED="$reset_existing" \
    MOCK_DATA_DIR="$DATA_DIR" \
    ./mvnw -q spring-boot:run -Dspring-boot.run.arguments="--spring.main.web-application-type=none"
  )
}

repair_flyway_metadata() {
  (
    cd "$PROJECT_ROOT/backend"
    MOCK_DB_URL="$JDBC_URL" \
    MOCK_DB_USERNAME="$DB_USER" \
    MOCK_DB_PASSWORD="$DB_PASSWORD" \
    ./mvnw -q spring-boot:run \
      -Dspring-boot.run.main-class=com.sunflower.reputationrisk.infrastructure.flyway.FlywayRepairMain
  )
}

# Removes only a failed Flyway history entry and aligns recorded checksums;
# it does not clear business rows. Required after an interrupted V9006 DDL.
repair_flyway_metadata
remaining_failed_migrations="$(mysql --login-path="$LOGIN_PATH" --database="$DB_NAME" --batch --raw --skip-column-names \
  --execute="SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0;")"
if [[ "$remaining_failed_migrations" != "0" ]]; then
  echo "Flyway repair did not clear all failed migration records." >&2
  exit 5
fi
# Flyway executes V9005–V9007 before the opt-in reset runner starts.
run_import true
# A second import must leave data counts and business keys unchanged.
run_import false

mysql --login-path="$LOGIN_PATH" --database="$DB_NAME" --batch --raw --table --execute="
SELECT version, description, success
  FROM flyway_schema_history
 WHERE version IN ('9005', '9006', '9007')
 ORDER BY version;
SELECT 'publisher_account' AS table_name, COUNT(*) AS row_count FROM publisher_account WHERE is_simulated=1 AND data_version='$DATA_VERSION'
UNION ALL SELECT 'raw_public_opinion', COUNT(*) FROM raw_public_opinion WHERE is_simulated=1 AND data_version='$DATA_VERSION'
UNION ALL SELECT 'public_opinion_comment', COUNT(*) FROM public_opinion_comment WHERE is_simulated=1 AND data_version='$DATA_VERSION'
UNION ALL SELECT 'metric_snapshot', COUNT(*) FROM metric_snapshot WHERE is_simulated=1 AND data_version='$DATA_VERSION'
UNION ALL SELECT 'public_opinion_event', COUNT(*) FROM public_opinion_event WHERE is_simulated=1 AND data_version='$DATA_VERSION'
UNION ALL SELECT 'event_content_relation', COUNT(*) FROM event_content_relation WHERE is_simulated=1 AND data_version='$DATA_VERSION'
UNION ALL SELECT 'content_propagation_relation', COUNT(*) FROM content_propagation_relation WHERE is_simulated=1 AND data_version='$DATA_VERSION'
UNION ALL SELECT 'mock_ground_truth', COUNT(*) FROM mock_ground_truth WHERE is_simulated=1 AND data_version='$DATA_VERSION';
SELECT table_name, extra
  FROM information_schema.columns
 WHERE table_schema=DATABASE() AND column_name='id'
   AND table_name IN ('ingestion_batch','publisher_account','raw_public_opinion','public_opinion_comment','metric_snapshot','public_opinion_event','event_content_relation','content_propagation_relation','content_analysis','event_aggregation_run','event_aggregation_detail','event_risk_assessment','mock_ground_truth')
 ORDER BY table_name;
SELECT
  (SELECT COUNT(*) FROM public_opinion_comment c LEFT JOIN raw_public_opinion r ON r.id=c.content_id WHERE r.id IS NULL) AS comments_without_content,
  (SELECT COUNT(*) FROM public_opinion_comment c LEFT JOIN public_opinion_comment p ON p.id=c.parent_comment_id WHERE c.parent_comment_id IS NOT NULL AND p.id IS NULL) AS comments_without_parent,
  (SELECT COUNT(*) FROM event_content_relation r LEFT JOIN public_opinion_event e ON e.id=r.event_id WHERE e.id IS NULL) AS relations_without_event,
  (SELECT COUNT(*) FROM event_content_relation r LEFT JOIN raw_public_opinion o ON o.id=r.content_id WHERE o.id IS NULL) AS relations_without_content,
  (SELECT COUNT(*) FROM mock_ground_truth g LEFT JOIN raw_public_opinion o ON o.id=g.opinion_id WHERE o.id IS NULL) AS ground_truth_without_content;
SELECT
  (SELECT COUNT(*) FROM raw_public_opinion WHERE is_simulated=1 AND data_version='$DATA_VERSION' AND CONCAT_WS(' ', title,content_text,cleaned_text,CAST(raw_payload AS CHAR)) REGEXP '模拟|样本|合成|测试|虚构|评测|不对应任何真实|不对应真实|记录[ ：:：-]*[A-Za-z]*-?[0-9]{2,}|评论[ ：:：-]*[0-9]{2,}|受理编号|CASE-[0-9]+|COMMENT-[0-9]+')
 + (SELECT COUNT(*) FROM public_opinion_comment WHERE is_simulated=1 AND data_version='$DATA_VERSION' AND comment_text REGEXP '模拟|样本|合成|测试|虚构|评测|不对应任何真实|不对应真实|记录[ ：:：-]*[A-Za-z]*-?[0-9]{2,}|评论[ ：:：-]*[0-9]{2,}|受理编号|CASE-[0-9]+|COMMENT-[0-9]+')
 + (SELECT COUNT(*) FROM publisher_account WHERE is_simulated=1 AND data_version='$DATA_VERSION' AND CONCAT_WS(' ',display_name,profile_url) REGEXP '模拟|样本|合成|测试|虚构|评测|不对应任何真实|不对应真实|记录[ ：:：-]*[A-Za-z]*-?[0-9]{2,}|评论[ ：:：-]*[0-9]{2,}|受理编号|CASE-[0-9]+|COMMENT-[0-9]+')
 + (SELECT COUNT(*) FROM public_opinion_event WHERE is_simulated=1 AND data_version='$DATA_VERSION' AND CONCAT_WS(' ',event_title,event_summary) REGEXP '模拟|样本|合成|测试|虚构|评测|不对应任何真实|不对应真实|记录[ ：:：-]*[A-Za-z]*-?[0-9]{2,}|评论[ ：:：-]*[0-9]{2,}|受理编号|CASE-[0-9]+|COMMENT-[0-9]+')
 + (SELECT COUNT(*) FROM mock_ground_truth WHERE is_simulated=1 AND data_version='$DATA_VERSION' AND CONCAT_WS(' ',core_appeal,label_source_code) REGEXP '模拟|样本|合成|测试|虚构|评测|不对应任何真实|不对应真实|记录[ ：:：-]*[A-Za-z]*-?[0-9]{2,}|评论[ ：:：-]*[0-9]{2,}|受理编号|CASE-[0-9]+|COMMENT-[0-9]+') AS visible_text_marker_count;
WITH pinned(event_code) AS (
  SELECT 'EVT-0215NY607ZWV5' UNION ALL SELECT 'EVT-0215NY607ZWV6' UNION ALL SELECT 'EVT-0215NY607ZWV7' UNION ALL SELECT 'EVT-0215NY607ZWV8'
  UNION ALL SELECT 'EVT-0215NY607ZWV9' UNION ALL SELECT 'EVT-0215NY607ZWVA' UNION ALL SELECT 'EVT-0215NY607ZWVB' UNION ALL SELECT 'EVT-0215NY607ZWVC'
  UNION ALL SELECT 'EVT-0215NY607ZWVE' UNION ALL SELECT 'EVT-0215NY607ZWVF' UNION ALL SELECT 'EVT-0215NY607ZWVG' UNION ALL SELECT 'EVT-0215NY607ZWVH'
  UNION ALL SELECT 'EVT-0215NY607ZWVP' UNION ALL SELECT 'EVT-0215NY607ZWVQ' UNION ALL SELECT 'EVT-0215NY607ZWVR' UNION ALL SELECT 'EVT-0215NY607ZWVT'
)
SELECT p.event_code,
       e.id AS event_id,
       COUNT(DISTINCT r.content_id) AS primary_content_count,
       COUNT(DISTINCT risk.id) AS risk_count,
       COUNT(DISTINCT route.id) AS routing_count,
       COUNT(DISTINCT work.id) AS work_order_count,
       COUNT(DISTINCT kc.id) AS knowledge_candidate_count
  FROM pinned p
  LEFT JOIN public_opinion_event e ON e.event_code=p.event_code AND e.data_version='$DATA_VERSION'
  LEFT JOIN event_content_relation r ON r.event_id=e.id AND r.relation_type_code='PRIMARY_CONTENT'
  LEFT JOIN event_risk_assessment risk ON risk.event_id=e.id AND risk.assessment_key='event-risk-baseline-v1' AND risk.assessment_status IN ('SUCCESS','PARTIAL')
  LEFT JOIN routing_record route ON route.event_id=e.id
  LEFT JOIN work_order work ON work.event_id=e.id
  LEFT JOIN knowledge_candidate kc ON kc.event_id=e.id
 GROUP BY p.event_code,e.id
 ORDER BY p.event_code;
"
