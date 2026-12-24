#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TOKEN="${TOKEN:-$("${ROOT}/scripts/token.sh" admin admin)}"
AUTH=( -H "Authorization: Bearer ${TOKEN}" )

echo "Waiting for ${BASE_URL}/actuator/health ..."
for i in $(seq 1 90); do
  if curl -fsS "${BASE_URL}/actuator/health" >/dev/null 2>&1; then
    break
  fi
  sleep 2
done

echo "Uploading sample help-center docs"
existing="$(curl -fsS "${BASE_URL}/api/v1/documents" "${AUTH[@]}")"
for file in "${ROOT}"/src/main/resources/kb/*.md; do
  name="$(basename "$file")"
  already="$(python3 -c 'import json,sys; docs=json.load(sys.stdin); name=sys.argv[1]; print("yes" if any(d.get("title")==name and d.get("status")=="INDEXED" for d in docs) else "no")' "$name" <<<"$existing")"
  if [[ "$already" == "yes" ]]; then
    echo "  -> ${name} (already indexed)"
    continue
  fi
  echo "  -> ${name}"
  resp="$(curl -fsS -X POST "${BASE_URL}/api/v1/documents" \
    "${AUTH[@]}" \
    -F "file=@${file};type=text/markdown" \
    -F "title=${name}" \
    -F "product=billing")"
  job_id="$(python3 -c 'import json,sys; print(json.load(sys.stdin)["jobId"])' <<<"$resp")"
  for i in $(seq 1 60); do
    status="$(curl -fsS "${BASE_URL}/api/v1/ingestion-jobs/${job_id}" "${AUTH[@]}" | python3 -c 'import json,sys; print(json.load(sys.stdin)["status"])')"
    if [[ "$status" == "COMPLETED" ]]; then
      break
    fi
    if [[ "$status" == "FAILED" ]]; then
      echo "Ingestion failed for ${name}" >&2
      exit 1
    fi
    sleep 1
  done
done

AGENT_TOKEN="${AGENT_TOKEN:-$("${ROOT}/scripts/token.sh" agent agent)}"

echo
echo "Demo Q&A"
curl -fsS -X POST "${BASE_URL}/api/v1/qa" \
  -H "Authorization: Bearer ${AGENT_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"question":"How long is the first-subscription refund window?","product":"billing"}'
echo
echo
echo "Demo triage"
curl -fsS -X POST "${BASE_URL}/api/v1/triage" \
  -H "Authorization: Bearer ${AGENT_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"subject":"Duplicate charge","body":"I was billed twice for INV-2026-000184. Please refund.","product":"billing"}'
echo
