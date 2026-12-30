#!/usr/bin/env bash
# P1 end-to-end smoke: catalog -> pricing -> stock -> cart -> checkout -> order -> payment -> ship -> refund
set -euo pipefail
BASE=http://localhost:18880
H='Content-Type: application/json'
STAMP=$(date +%s)
BUYER="demo-buyer-$STAMP"
UID_HDR="X-User-Id: $BUYER"

echo "== 1. create category / spu / sku =="
CAT=$(curl -sf -X POST "$BASE/v1/catalog/categories" -H "$H" -d '{"name":"Electronics"}')
echo "$CAT"
SPU=$(curl -sf -X POST "$BASE/v1/catalog/spus" -H "$H" -d "{\"categoryId\":\"$(echo "$CAT" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')\",\"title\":\"Demo Headphones\"}")
echo "$SPU"
SKU=$(curl -sf -X POST "$BASE/v1/catalog/skus" -H "$H" -d "{\"spuId\":\"$(echo "$SPU" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')\",\"skuCode\":\"DEMO-SKU-$STAMP\",\"attributes\":\"{}\"}")
SKU_ID=$(echo "$SKU" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
echo "$SKU"
curl -sf -X POST "$BASE/v1/catalog/skus/$SKU_ID/status" -H "$H" -d '{"status":"ACTIVE"}'; echo

echo "== 2. set price + stock =="
curl -sf -X POST "$BASE/v1/catalog/prices" -H "$H" -d "{\"skuId\":\"$SKU_ID\",\"amount\":\"120.00\",\"currency\":\"CNY\"}"; echo
curl -sf -X POST "$BASE/v1/inventory/$SKU_ID/stock" -H "$H" -d '{"saleLimit":10,"available":10}'; echo

echo "== 3. add to cart + quote =="
curl -sf -X POST "$BASE/v1/cart/items" -H "$H" -H "$UID_HDR" -d "{\"skuId\":\"$SKU_ID\",\"quantity\":2}"; echo
curl -sf "$BASE/v1/checkout/quote" -H "$UID_HDR"; echo

echo "== 4. place order (idempotent) =="
KEY="order-$STAMP"
ORDER=$(curl -sf -X POST "$BASE/v1/orders" -H "$H" -H "$UID_HDR" -d "{\"idempotencyKey\":\"$KEY\",\"addressJson\":\"{\\\"city\\\":\\\"Hangzhou\\\"}\"}")
ORDER_ID=$(echo "$ORDER" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
echo "$ORDER"
echo "-- duplicate submit --"
curl -s -X POST "$BASE/v1/orders" -H "$H" -H "$UID_HDR" -d "{\"idempotencyKey\":\"$KEY\"}" | python3 -c 'import sys,json;d=json.load(sys.stdin);assert d["id"]==sys.argv[1];print("idempotent OK")' "$ORDER_ID"

echo "== 5. create + confirm payment =="
PAY=$(curl -sf -X POST "$BASE/v1/orders/$ORDER_ID/payments" -H "$H" -d "{\"idempotencyKey\":\"pay-$STAMP\"}")
PAY_ID=$(echo "$PAY" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
echo "$PAY"
curl -sf -X POST "$BASE/v1/payments/$PAY_ID/confirm"; echo

echo "== 6. ship / receive / complete =="
curl -sf -X POST "$BASE/v1/orders/$ORDER_ID/ship" -H "$H" -d '{"carrier":"SF","trackingNo":"SF123"}'; echo
curl -sf -X POST "$BASE/v1/orders/$ORDER_ID/receive"; echo
curl -sf -X POST "$BASE/v1/orders/$ORDER_ID/complete"; echo

echo "== 6b. Q01: timeout + query lag (lost ack) =="
# visibilityDelaySeconds=30: provider accepted the refund but query view is not visible yet
R1=$(curl -sf -X POST "$BASE/v1/orders/$ORDER_ID/refund" -H "$H" -d "{\"idempotencyKey\":\"refund-lost-$STAMP\",\"amount\":\"10.00\",\"reason\":\"lost-ack\",\"visibilityDelaySeconds\":30}")
echo "$R1"
RID=$(echo "$R1" | python3 -c 'import sys,json;d=json.load(sys.stdin);assert d["status"]=="PROCESSING" and d["confirmed"] is False,d;print(d["afterSaleId"])')
# same key retry must NOT create a second refund
R2=$(curl -sf -X POST "$BASE/v1/orders/$ORDER_ID/refund" -H "$H" -d "{\"idempotencyKey\":\"refund-lost-$STAMP\",\"amount\":\"10.00\",\"reason\":\"lost-ack\",\"visibilityDelaySeconds\":30}")
echo "$R2" | python3 -c 'import sys,json;d=json.load(sys.stdin);assert d["afterSaleId"]==sys.argv[1],d;print("no duplicate refund OK")' "$RID"
# make authoritative provider receipt visible, reconcile -> succeeded with evidence
PRID=$(curl -sf "$BASE/v1/refunds" | python3 -c 'import sys,json;d=json.load(sys.stdin);r=next(x for x in d if x["afterSaleId"]==sys.argv[1]);print(r["id"])' "$RID")
curl -sf "$BASE/v1/after-sales/$RID" | python3 -c 'import sys,json;d=json.load(sys.stdin);assert d["status"]=="PROCESSING",d;print("unresolved not claimed OK")'
curl -sf -X POST "$BASE/v1/refunds/$PRID/make-visible" -H "$H" -d '{"status":"SUCCEEDED"}'; echo
curl -sf "$BASE/v1/after-sales/$RID" | python3 -c 'import sys,json;d=json.load(sys.stdin);assert d["status"]=="SUCCEEDED" and d["providerRefundId"],d;print("late receipt reconciled OK")'

echo "== 6c. normal refund + idempotency =="
curl -sf -X POST "$BASE/v1/orders/$ORDER_ID/refund" -H "$H" -d "{\"idempotencyKey\":\"refund-$STAMP\",\"amount\":\"30.00\",\"reason\":\"demo\"}" | python3 -c 'import sys,json;d=json.load(sys.stdin);assert d["status"]=="SUCCEEDED" and d["confirmed"] is True,d;print("refund OK")'
curl -sf -X POST "$BASE/v1/orders/$ORDER_ID/refund" -H "$H" -d "{\"idempotencyKey\":\"refund-$STAMP\",\"amount\":\"30.00\",\"reason\":\"demo\"}" | python3 -c 'import sys,json;d=json.load(sys.stdin);assert d["status"]=="SUCCEEDED" and d["confirmed"] is True,d;print("refund idempotent OK")'

echo "== 7. ledger + inventory health =="
curl -sf "$BASE/v1/ledger/health"; echo
curl -sf "$BASE/v1/inventory/$SKU_ID"; echo
