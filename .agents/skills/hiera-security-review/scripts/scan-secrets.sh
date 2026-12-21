#!/usr/bin/env bash
# Scans the repository for likely secrets and credentials.
# Usage: scan-secrets.sh [path ...]   (defaults to the repo root)
# Exit code: 0 when clean, 1 when findings exist.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/../../../.." && pwd)"
TARGETS=("$@")
if [ ${#TARGETS[@]} -eq 0 ]; then
  TARGETS=("${ROOT}")
fi

# High-signal patterns. Deliberately avoids matching test fixtures and docs placeholders.
PATTERN='(sk-[A-Za-z0-9]{20,}|AKIA[0-9A-Z]{16}|ghp_[A-Za-z0-9]{36}|-----BEGIN (RSA|EC|OPENSSH|PRIVATE) PRIVATE KEY-----|xox[baprs]-[A-Za-z0-9-]{10,}|eyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,})'

EXCLUDES=(
  --glob '!**/target/**'
  --glob '!**/node_modules/**'
  --glob '!**/.git/**'
  --glob '!**/*.md'
  --glob '!**/package-lock.json'
  --glob '!**/pnpm-lock.yaml'
)

if ! command -v rg >/dev/null 2>&1; then
  echo "error: ripgrep (rg) is required but not installed" >&2
  exit 2
fi

FINDINGS="$(rg --line-number --no-heading --color never "${EXCLUDES[@]}" -e "${PATTERN}" "${TARGETS[@]}" 2>/dev/null || true)"

if [ -n "${FINDINGS}" ]; then
  echo "Potential secrets found:"
  echo "${FINDINGS}"
  echo
  echo "Review each hit: real secret? rotate and remove it; test fixture? make it obviously fake."
  exit 1
fi

echo "No high-signal secrets detected."
exit 0
