#!/usr/bin/env bash
set -euo pipefail
curl -s -X POST http://localhost:8080/bff/v1/me | jq .
curl -s http://localhost:8080/smartbadge/bff/api/v1/leave | jq .
curl -s -X POST http://localhost:8080/smartbadge/bff/api/v1/leave/submit -H 'Content-Type: application/json' -d '{"leaveId":"AL"}' | jq .
curl -s http://localhost:8080/smartbadge/bff/api/v1/leave/requests | jq .
