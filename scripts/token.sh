#!/usr/bin/env bash
set -euo pipefail

KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8180}"
REALM="${KEYCLOAK_REALM:-ledgerly}"
CLIENT_ID="${KEYCLOAK_CLIENT_ID:-copilot-cli}"
USERNAME="${1:-${KEYCLOAK_USERNAME:-admin}}"
PASSWORD="${2:-${KEYCLOAK_PASSWORD:-$USERNAME}}"

curl -fsS -X POST "${KEYCLOAK_URL}/realms/${REALM}/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=${CLIENT_ID}" \
  -d "username=${USERNAME}" \
  -d "password=${PASSWORD}" \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])'
