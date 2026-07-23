#!/usr/bin/env bash
set -euo pipefail

# Batch rerun multi-agent assessment for currently visible events through the real backend API.
# It does not touch the database directly.
#
# Usage:
#   LOCAL_AUTH_PASSWORD='Sunflower2026!' scripts/rerun_visible_events_multi_agent.sh
#
# Optional environment variables:
#   API_BASE=http://localhost:8080/api/v1
#   LOGIN_NAME=opinion.analyst
#   LOCAL_AUTH_PASSWORD=...
#   LIMIT=24
#   PAGE_SIZE=24
#   INCLUDE_RESPONSE_DRAFT=true
#   SLEEP_SECONDS=0.3
#   CURL_MAX_TIME_SECONDS=1800
#   YES=true

API_BASE="${API_BASE:-http://localhost:8080/api/v1}"
LOGIN_NAME="${LOGIN_NAME:-opinion.analyst}"
LIMIT="${LIMIT:-24}"
PAGE_SIZE="${PAGE_SIZE:-$LIMIT}"
INCLUDE_RESPONSE_DRAFT="${INCLUDE_RESPONSE_DRAFT:-true}"
SLEEP_SECONDS="${SLEEP_SECONDS:-0.3}"
CURL_MAX_TIME_SECONDS="${CURL_MAX_TIME_SECONDS:-1800}"

need() {
  command -v "$1" >/dev/null 2>&1 || {
    echo "Missing required command: $1" >&2
    exit 1
  }
}

json_get() {
  python3 -c '
import json, sys
path = sys.argv[1].split(".")
raw = sys.stdin.read()
data = json.loads(raw)
value = data
for key in path:
    if isinstance(value, list):
        value = value[int(key)]
    else:
        value = value.get(key)
    if value is None:
        break
if isinstance(value, (dict, list)):
    print(json.dumps(value, ensure_ascii=False))
elif value is not None:
    print(value)
' "$1"
}

need curl
need python3

if [[ -z "${LOCAL_AUTH_PASSWORD:-}" ]]; then
  if [[ -t 0 ]]; then
    read -r -s -p "请输入 ${LOGIN_NAME} 的本地登录口令: " LOCAL_AUTH_PASSWORD
    echo
  else
    echo "LOCAL_AUTH_PASSWORD is required when stdin is not interactive." >&2
    exit 1
  fi
fi

echo "API: ${API_BASE}"
echo "登录账户: ${LOGIN_NAME}"
echo "计划最多重新研判: ${LIMIT} 起事件"
echo "单事件最长等待: ${CURL_MAX_TIME_SECONDS} 秒"
echo

LOGIN_PAYLOAD="$(LOGIN_NAME_VALUE="${LOGIN_NAME}" LOCAL_AUTH_PASSWORD_VALUE="${LOCAL_AUTH_PASSWORD}" python3 - <<'PY'
import json, os
print(json.dumps({"loginName": os.environ["LOGIN_NAME_VALUE"], "password": os.environ["LOCAL_AUTH_PASSWORD_VALUE"]}, ensure_ascii=False))
PY
)"

LOGIN_RESPONSE="$(curl -sS --fail-with-body \
  -X POST "${API_BASE}/auth/login" \
  -H 'Content-Type: application/json' \
  --data "${LOGIN_PAYLOAD}")" || {
    echo "登录失败，请确认后端已启动、账户口令正确、API_BASE 正确。" >&2
    exit 1
  }

TOKEN="$(printf '%s' "${LOGIN_RESPONSE}" | json_get data.accessToken)"
if [[ -z "${TOKEN}" ]]; then
  echo "登录响应中没有 accessToken。" >&2
  exit 1
fi

EVENT_RESPONSE="$(curl -sS --fail-with-body \
  "${API_BASE}/events?pageNo=1&pageSize=${PAGE_SIZE}&sentimentScope=ALL&sortBy=lastPublishedAt&sortDirection=DESC" \
  -H "Authorization: Bearer ${TOKEN}")" || {
    echo "获取事件列表失败，请确认当前账户有事件访问权限。" >&2
    exit 1
  }

EVENT_FILE="$(mktemp)"
trap 'rm -f "${EVENT_FILE}"' EXIT
printf '%s' "${EVENT_RESPONSE}" | python3 -c '
import json, sys
limit = int(sys.argv[1])
payload = json.load(sys.stdin)
items = payload.get("data", {}).get("items", [])[:limit]
for item in items:
    print(json.dumps({
        "eventId": item.get("eventId"),
        "eventCode": item.get("eventCode"),
        "title": item.get("title"),
    }, ensure_ascii=False))
' "$LIMIT" > "${EVENT_FILE}"

COUNT="$(wc -l < "${EVENT_FILE}" | tr -d ' ')"
if [[ "${COUNT}" == "0" ]]; then
  echo "当前账号可见范围内没有事件。"
  exit 0
fi

echo "将重新触发 ${COUNT} 起事件的多智能体研判。"
echo "注意：executionMode=MODEL_PREFERRED，若模型配置已生效，可能产生模型调用费用。"
if [[ "${YES:-false}" != "true" ]]; then
  read -r -p "确认继续？输入 YES 继续: " CONFIRM
  if [[ "${CONFIRM}" != "YES" ]]; then
    echo "已取消。"
    exit 0
  fi
fi

REQUEST_BODY="$(INCLUDE_RESPONSE_DRAFT_VALUE="${INCLUDE_RESPONSE_DRAFT}" python3 - <<'PY'
import json, os
print(json.dumps({
    "forceRegenerate": True,
    "includeResponseDraft": os.environ["INCLUDE_RESPONSE_DRAFT_VALUE"].lower() == "true",
    "executionMode": "MODEL_PREFERRED",
}, ensure_ascii=False))
PY
)"

SUCCESS=0
FAILED=0
INDEX=0

while IFS= read -r line; do
  INDEX=$((INDEX + 1))
  EVENT_ID="$(printf '%s' "${line}" | json_get eventId)"
  EVENT_CODE="$(printf '%s' "${line}" | json_get eventCode)"
  TITLE="$(printf '%s' "${line}" | json_get title)"
  printf '[%02d/%02d] %s %s\n' "${INDEX}" "${COUNT}" "${EVENT_CODE:-$EVENT_ID}" "${TITLE}"

  HTTP_BODY="$(mktemp)"
  HTTP_CODE="$(curl -sS \
    -X POST "${API_BASE}/events/${EVENT_ID}/multi-agent-assessments" \
    -H "Authorization: Bearer ${TOKEN}" \
    -H 'Content-Type: application/json' \
    --data "${REQUEST_BODY}" \
    --connect-timeout 5 \
    --max-time "${CURL_MAX_TIME_SECONDS}" \
    -o "${HTTP_BODY}" \
    -w '%{http_code}')" || HTTP_CODE="000"

  if [[ "${HTTP_CODE}" =~ ^2 ]]; then
    python3 - "${HTTP_BODY}" <<'PY'
import json, sys
payload = json.load(open(sys.argv[1]))
data = payload.get("data", {})
runs = data.get("agentResults", [])
modes = {}
for run in runs:
    modes[run.get("generationMode", "UNKNOWN")] = modes.get(run.get("generationMode", "UNKNOWN"), 0) + 1
status = data.get("overallStatus", "UNKNOWN")
confidence = data.get("overallConfidence")
print(f"  成功：总体状态={status}，置信度={confidence}，运行方式={modes}")
PY
    SUCCESS=$((SUCCESS + 1))
  else
    echo "  失败：HTTP ${HTTP_CODE}"
    python3 - "${HTTP_BODY}" <<'PY' || true
import json, sys
try:
    payload = json.load(open(sys.argv[1]))
    print("  原因：" + str(payload.get("message") or payload.get("code") or payload))
except Exception:
    print(open(sys.argv[1]).read()[:500])
PY
    FAILED=$((FAILED + 1))
  fi
  rm -f "${HTTP_BODY}"
  sleep "${SLEEP_SECONDS}"
done < "${EVENT_FILE}"

echo
echo "批量重新研判完成：成功 ${SUCCESS} 起，失败 ${FAILED} 起。"
echo "可刷新 /dashboard 查看新的模型调用 / 安全模板调用统计。"
