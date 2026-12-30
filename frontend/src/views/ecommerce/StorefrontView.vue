<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ecommerceApi } from '@/api/ecommerce'
import { newIdempotencyKey } from '@/api/http'
import type { CartItem, CheckoutQuote, OrderView, SkuItem } from '@/types'

const skus = ref<SkuItem[]>([])
const cart = ref<CartItem[]>([])
const quote = ref<CheckoutQuote | null>(null)
const orders = ref<OrderView[]>([])
const chainIntact = ref(true)
const busy = ref(false)

async function refresh() {
  const [s, c, o, h] = await Promise.all([
    ecommerceApi.listSkus(),
    ecommerceApi.listCart(),
    ecommerceApi.listOrders(),
    ecommerceApi.ledgerHealth(),
  ])
  skus.value = s
  cart.value = c
  orders.value = o
  chainIntact.value = h.chainIntact
  try {
    quote.value = await ecommerceApi.quote()
  } catch {
    quote.value = null
  }
}

async function add(skuId: string) {
  await ecommerceApi.addToCart(skuId)
  ElMessage.success('已加入购物车')
  await refresh()
}

async function changeQty(skuId: string, qty: number) {
  await ecommerceApi.setQuantity(skuId, qty)
  await refresh()
}

async function checkout() {
  busy.value = true
  try {
    const order = await ecommerceApi.placeOrder(newIdempotencyKey())
    const payment = await ecommerceApi.createPayment(order.id, newIdempotencyKey())
    await ecommerceApi.confirmPayment(payment.id)
    ElMessage.success(`下单支付成功：${order.orderNo}`)
    await refresh()
  } finally {
    busy.value = false
  }
}

onMounted(refresh)
</script>

<template>
  <div class="shop">
    <el-alert
      :title="chainIntact ? '账本哈希链校验通过' : '账本哈希链异常'"
      :type="chainIntact ? 'success' : 'error'"
      :closable="false"
      show-icon
    />

    <el-row :gutter="16" class="row">
      <el-col :span="16">
        <el-card shadow="never">
          <template #header>商品列表</template>
          <el-table :data="skus" empty-text="暂无上架商品">
            <el-table-column prop="title" label="商品" />
            <el-table-column prop="sku_code" label="SKU" />
            <el-table-column label="价格">
              <template #default="{ row }">¥{{ row.price ?? '--' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120">
              <template #default="{ row }">
                <el-button size="small" type="primary" @click="add(row.id)">加购</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :span="8">
        <el-card shadow="never">
          <template #header>购物车（DB 为真源）</template>
          <el-table :data="cart" size="small" empty-text="购物车为空">
            <el-table-column prop="title" label="商品" />
            <el-table-column label="数量" width="110">
              <template #default="{ row }">
                <el-input-number
                  size="small"
                  :model-value="row.quantity"
                  :min="0"
                  @change="(v: number) => changeQty(row.sku_id, v ?? 0)"
                />
              </template>
            </el-table-column>
          </el-table>
          <div v-if="quote" class="quote">
            <div>商品小计：¥{{ quote.subtotal }}</div>
            <div>优惠：¥{{ quote.discount }}</div>
            <div>运费：¥{{ quote.freight }}</div>
            <div class="payable">应付：¥{{ quote.payable }}</div>
            <el-button type="primary" :loading="busy" @click="checkout">结算并支付</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="orders">
      <template #header>我的订单</template>
      <el-table :data="orders" empty-text="暂无订单">
        <el-table-column prop="orderNo" label="订单号" />
        <el-table-column prop="payable" label="实付" />
        <el-table-column prop="status" label="状态" />
        <el-table-column prop="createdAt" label="创建时间" />
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.row { margin-bottom: 16px; }
.quote { margin-top: 16px; display: grid; gap: 6px; }
.payable { font-size: 18px; font-weight: 700; color: var(--hiera-primary); }
</style>
