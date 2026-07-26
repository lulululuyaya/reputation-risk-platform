#!/usr/bin/env bash
set -euo pipefail
ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
if [[ -f "$ROOT_DIR/.env.local" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$ROOT_DIR/.env.local" || { echo "无法加载 .env.local，请检查变量值是否使用引号包裹空格路径。" >&2; exit 1; }
  set +a
fi
: "${DAILY_REPORT_PDF_ENABLED:=true}"
export DAILY_REPORT_PDF_ENABLED
if [[ -n "${DAILY_REPORT_PDF_FONT_PATH:-}" ]]; then
  [[ -r "$DAILY_REPORT_PDF_FONT_PATH" ]] || { echo "PDF font is not readable: $(basename "$DAILY_REPORT_PDF_FONT_PATH")" >&2; exit 1; }
  echo "PDF enabled=${DAILY_REPORT_PDF_ENABLED}, font source=CONFIGURED, file=$(basename "$DAILY_REPORT_PDF_FONT_PATH")"
else
  echo "PDF enabled=${DAILY_REPORT_PDF_ENABLED}, font source=auto-detect"
fi
exec "$ROOT_DIR/backend/mvnw" -f "$ROOT_DIR/backend/pom.xml" spring-boot:run -Dspring-boot.run.profiles=local
