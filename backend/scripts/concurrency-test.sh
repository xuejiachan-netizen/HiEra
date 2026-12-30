#!/usr/bin/env bash
# Concurrency test: 100 parallel orders compete for 10 units of a single SKU; must never oversell.
set -euo pipefail
BASE=http://localhost:18880
H='Content-Type: application/json'
STAMP=$(date +%s)
BUYER="stress-$STAMP"

CAT=$(curl -sf -X POST "$BASE/v1/catalog/categories" -H "$H" -d '{"name":"Stress"}')
SPU=$(curl -sf -X POST "$BASE/v1/catalog/spus" -H "$H" -d "{\"categoryId\":\"$(echo "$CAT" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')\",\"title\":\"Stress SKU\"}")
SKU=$(curl -sf -X POST "$BASE/v1/catalog/skus" -H "$H" -d "{\"spuId\":\"$(echo "$SPU" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')\",\"skuCode\":\"STRESS-$STAMP\"}")
SKU_ID=$(echo "$SKU" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
curl -sf -X POST "$BASE/v1/catalog/skus/$SKU_ID/status" -H "$H" -d '{"status":"ACTIVE"}' >/dev/null
curl -sf -X POST "$BASE/v1/catalog/prices" -H "$H" -d "{\"skuId\":\"$SKU_ID\",\"amount\":\"10.00\"}" >/dev/null
curl -sf -X POST "$BASE/v1/inventory/$SKU_ID/stock" -H "$H" -d '{"saleLimit":10,"available":10}' >/dev/null
curl -sf -X POST "$BASE/v1/cart/items" -H "$H" -H "X-User-Id: $BUYER" -d "{\"skuId\":\"$SKU_ID\",\"quantity\":1}" >/dev/null

TMP=$(mktemp -d)
for i in $(seq 1 100); do
  (
    CODE=$(curl -s -o "$TMP/$i.json" -w '%{http_code}' -X POST "$BASE/v1/orders" -H "$H" -H "X-User-Id: $BUYER" \
      -d "{\"idempotencyKey\":\"stress-$STAMP-$i\"}")
    echo "$CODE" > "$TMP/$i.code"
  ) &
done
wait

CREATED=$(cat "$TMP"/*.code | grep -c '^201$' || true)
FAILED=$(cat "$TMP"/*.code | grep -cv '^201$' || true)
STOCK=$(curl -sf "$BASE/v1/inventory/$SKU_ID" | python3 -c 'import sys,json;d=json.load(sys.stdin);print(d["available"],d["reserved"],d["confirmed"])')
echo "created=$CREATED out_of_stock_or_rejected=$FAILED stock(available,reserved,confirmed)=$STOCK"
rm -rf "$TMP"
test "$CREATED" -eq 10
test "$FAILED" -eq 90
