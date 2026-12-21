<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { approvalsApi, ledgerApi } from '@/api/approvals'
import MetricCard from '@/components/charts/MetricCard.vue'
import TrendChart from '@/components/charts/TrendChart.vue'

// v0.1: the aggregate metrics endpoint is still being built on the backend,
// so the cards use representative sample data. The ledger health check is real.
const metrics = ref({
  paymentsToday: 128,
  successRate: '96.1%',
  monthSpend: '3,240.50 USD',
  pendingApprovals: 0,
})

const chainIntact = ref<boolean | null>(null)

const trend = {
  categories: ['12-05', '12-06', '12-07', '12-08', '12-09', '12-10', '12-11'],
  series: [
    { name: '成功', data: [88, 92, 101, 97, 110, 118, 123] },
    { name: '失败', data: [3, 2, 5, 4, 6, 5, 5] },
  ],
}

const merchants = {
  categories: ['api.openai.com', 'stripe.com', 'aws.amazonaws.com', 'anthropic.com', 'other'],
  series: [{ name: '花费 (USD)', data: [1240, 820, 610, 390, 180] }],
}

onMounted(async () => {
  try {
    const [health, pending] = await Promise.all([ledgerApi.health(), approvalsApi.pending()])
    chainIntact.value = health.chainIntact
    metrics.value.pendingApprovals = pending.length
  } catch {
    // backend may be offline during local UI work; cards keep their sample values
  }
})
</script>

<template>
  <div class="dashboard">
    <div class="metrics">
      <MetricCard label="今日支付" :value="metrics.paymentsToday" hint="笔" />
      <MetricCard label="成功率" :value="metrics.successRate" tone="success" />
      <MetricCard label="本月花费" :value="metrics.monthSpend" tone="warning" hint="额度 10,000 USD" />
      <MetricCard label="待审批" :value="metrics.pendingApprovals" tone="danger" />
    </div>

    <el-alert
      v-if="chainIntact !== null"
      class="chain-alert"
      :type="chainIntact ? 'success' : 'error'"
      :title="chainIntact ? '账本链完整性校验通过' : '账本链校验失败，请立即排查'"
      :closable="false"
      show-icon
    />

    <div class="charts">
      <TrendChart title="近 7 天支付趋势" :categories="trend.categories" :series="trend.series" />
      <TrendChart title="按商户花费 Top N" :categories="merchants.categories" :series="merchants.series" type="bar" />
    </div>
  </div>
</template>

<style scoped>
.metrics {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 16px;
}

.chain-alert {
  margin-top: 16px;
}

.charts {
  margin-top: 16px;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(420px, 1fr));
  gap: 16px;
}
</style>
