<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ledgerApi } from '@/api/approvals'
import { paymentsApi } from '@/api/payments'
import { useAuthStore } from '@/stores/auth'
import type { LedgerEvent, PaymentView } from '@/types'
import StatusTag from '@/components/payment/StatusTag.vue'
import LedgerTrail from '@/components/payment/LedgerTrail.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const payment = ref<PaymentView | null>(null)
const events = ref<LedgerEvent[]>([])
const loading = ref(false)
const comment = ref('')

const id = String(route.params.id)

async function load() {
  loading.value = true
  try {
    const [p, e] = await Promise.all([paymentsApi.get(id), ledgerApi.eventsFor(id)])
    payment.value = p
    events.value = e
  } finally {
    loading.value = false
  }
}

async function approve() {
  if (!payment.value) return
  const updated = await paymentsApi.approve(id, { approver: auth.user, comment: comment.value })
  payment.value = updated
  ElMessage.success('审批通过并已执行')
  await load()
}

async function reject() {
  if (!payment.value) return
  const updated = await paymentsApi.reject(id, { approver: auth.user, comment: comment.value })
  payment.value = updated
  ElMessage.info('已拒绝')
  await load()
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <el-page-header content="支付详情" @back="router.back()" />

    <template v-if="payment">
      <div class="section-card detail-card">
        <el-descriptions :column="3" border>
          <el-descriptions-item label="ID">
            <span class="mono">{{ payment.id }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="状态">
            <StatusTag :status="payment.status" />
          </el-descriptions-item>
          <el-descriptions-item label="协议引用">
            <span class="mono">{{ payment.protocolReference ?? '—' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="租户">{{ payment.tenantId }}</el-descriptions-item>
          <el-descriptions-item label="Agent">{{ payment.agentId }}</el-descriptions-item>
          <el-descriptions-item label="商户">{{ payment.merchant }}</el-descriptions-item>
          <el-descriptions-item label="金额">{{ payment.amount }} {{ payment.currency }}</el-descriptions-item>
          <el-descriptions-item label="用途" :span="2">{{ payment.purpose }}</el-descriptions-item>
          <el-descriptions-item label="审批任务">{{ payment.approvalTaskId ?? '—' }}</el-descriptions-item>
          <el-descriptions-item label="失败原因" :span="2">
            {{ payment.failureReason ?? '—' }}
          </el-descriptions-item>
        </el-descriptions>

        <div v-if="payment.status === 'AWAITING_APPROVAL'" class="approval-box">
          <div class="approval-title">待审批</div>
          <el-input v-model="comment" type="textarea" :rows="2" placeholder="审批备注（可选）" />
          <div class="approval-actions">
            <el-button type="primary" :disabled="!auth.canApprove" @click="approve">通过并执行</el-button>
            <el-button type="danger" plain :disabled="!auth.canApprove" @click="reject">拒绝</el-button>
          </div>
        </div>
      </div>

      <div class="section-card trail-card">
        <div class="card-title">账本轨迹</div>
        <LedgerTrail :events="events" />
      </div>
    </template>
  </div>
</template>

<style scoped>
.detail-card {
  margin-top: 16px;
}

.approval-box {
  margin-top: 16px;
  padding: 16px;
  border: 1px dashed var(--hiera-border);
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.approval-title {
  font-weight: 600;
}

.approval-actions {
  display: flex;
  gap: 8px;
}

.trail-card {
  margin-top: 16px;
}

.card-title {
  font-weight: 600;
  margin-bottom: 16px;
}
</style>
