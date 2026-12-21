#!/usr/bin/env bash
# Local smoke test: starts the app, exercises the payment lifecycle over HTTP, then stops it.
set -euo pipefail

JAVA_HOME="${JAVA_HOME:-$HOME/Library/Java/JavaVirtualMachines/openjdk-25/Contents/Home}"
JAR="hiera-app/target/hiera-app-0.1.0-SNAPSHOT.jar"
PORT=18880
BASE="http://localhost:${PORT}"
LOG=$(mktemp)

cd "$(dirname "$0")/.."
"${JAVA_HOME}/bin/java" -jar "$JAR" --server.port="${PORT}" >"${LOG}" 2>&1 &
PID=$!
trap 'kill ${PID} 2>/dev/null || true' EXIT

for _ in $(seq 1 40); do
  if curl -sf "${BASE}/actuator/health" >/dev/null 2>&1 || curl -s -o /dev/null "${BASE}/v1/approvals/pending"; then
    break
  fi
  sleep 0.5
done

echo "== 1. allowed payment (auto-settles) =="
curl -s -X POST "${BASE}/v1/payments" -H 'Content-Type: application/json' -d '{"tenantId":"demo","agentId":"agent-1","merchant":"api.openai.com","amount":"10.00","currency":"USD","purpose":"LLM inference","idempotencyKey":"smoke-1","mandateId":"m-1","credential":"x402/demo"}'; echo
echo "== 2. above approval threshold (awaits approval) =="
curl -s -X POST "${BASE}/v1/payments" -H 'Content-Type: application/json' -d '{"tenantId":"demo","agentId":"agent-1","merchant":"stripe.com","amount":"75.00","currency":"USD","purpose":"subscription","idempotencyKey":"smoke-2","mandateId":"m-2","credential":"x402/demo"}'; echo
echo "== 3. non-allowlisted merchant (rejected) =="
curl -s -X POST "${BASE}/v1/payments" -H 'Content-Type: application/json' -d '{"tenantId":"demo","agentId":"agent-1","merchant":"evil.example","amount":"5.00","currency":"USD","purpose":"nope","idempotencyKey":"smoke-3","mandateId":"m-3","credential":"x402/demo"}'; echo
echo "== 4. pending approvals =="
curl -s "${BASE}/v1/approvals/pending"; echo
echo "== 5. ledger chain health =="
curl -s "${BASE}/v1/ledger/health"; echo

echo "-- app log tail --"
tail -5 "${LOG}"
