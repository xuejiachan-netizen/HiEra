#!/usr/bin/env bash
# Flags money-handling risks: floating point money in Java, and unsafe number
# conversion of amounts in the frontend.
# Usage: scan-money-risks.sh
# Exit code: 0 when clean, 1 when findings exist.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/../../../.." && pwd)"
STATUS=0

if ! command -v rg >/dev/null 2>&1; then
  echo "error: ripgrep (rg) is required but not installed" >&2
  exit 2
fi

echo "== Java: double/float near money =="
JAVA_HITS="$(rg --line-number --no-heading --color never \
  --glob '!**/target/**' \
  --glob 'backend/**/*.java' \
  -e '(double|float)\s+(amount|price|total|balance|fee|cost)\b' \
  -e '\b(amount|price|total|balance|fee|cost)\s*[=+]\s*.*\.(doubleValue|floatValue)\(' \
  "${ROOT}" 2>/dev/null || true)"
if [ -n "${JAVA_HITS}" ]; then
  echo "${JAVA_HITS}"
  STATUS=1
else
  echo "clean"
fi

echo
echo "== Frontend: unsafe amount conversion =="
FE_HITS="$(rg --line-number --no-heading --color never \
  --glob '!**/node_modules/**' \
  --glob 'frontend/**/*.{ts,vue}' \
  -e 'Number\([^)]*[aA]mount' \
  -e '[aA]mount[^;]*(\.toFixed|parseFloat|parseInt|Number\()' \
  "${ROOT}" 2>/dev/null || true)"
if [ -n "${FE_HITS}" ]; then
  echo "${FE_HITS}"
  STATUS=1
else
  echo "clean"
fi

echo
if [ ${STATUS} -eq 0 ]; then
  echo "No money-handling risks detected."
else
  echo "Review the hits above: money must stay BigDecimal (Java) / string (frontend)."
fi
exit ${STATUS}
