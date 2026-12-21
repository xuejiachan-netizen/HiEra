<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { newIdempotencyKey } from '@/api/http'
import { paymentsApi } from '@/api/payments'
import { useAuthStore } from '@/stores/auth'
import { usePaymentsStore } from '@/stores/payments'
import type { CreatePaymentRequest } from '@/types'
import StatusTag from '@/components/payment/StatusTag.vue'

const router = useRouter()
const auth = useAuthStore()
const paymentsStore = usePaymentsStore()

const form = reactive<CreatePaymentRequest>({
  tenantId: auth.tenantId,
  agentId: 'agent-1',
  merchant: 'api.openai.com',
  amount: '10.00',
  currency: 'USD',
  purpose: 'LLM inference',
  idempotencyKey: newIdempotencyKey(),
  mandateId: 'mandate-1',
  credential: 'x402/demo-payload',
})

const submitting = ref(false)

async function submit() {
  submitting.value = true
  try {
    form.tenantId = auth.tenantId
    const payment = await paymentsApi.create(form)
    paymentsStore.upsert(payment)
    ElMessage.success(`支付已提交：${payment.status}`)
    form.idempotencyKey = newIdempotencyKey()
  } finally {
    submitting.value = false
  }
}

function openDetail(id: string) {
  router.push({ name: 'payment-detail', params: { id } })
}
</script>

<template>
  <div class="payments">
    <div class="section-card">
      <div class="card-title">创建测试支付</div>
      <el-form :model="form" label-width="110px" class="create-form">
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="Agent">
              <el-input v-model="form.agentId" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="商户">
              <el-input v-model="form.merchant" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="金额">
              <el-input v-model="form.amount">
                <template #append>{{ form.currency }}</template>
              </el-input>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="用途">
              <el-input v-model="form.purpose" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="Mandate">
              <el-input v-model="form.mandateId" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="凭证">
              <el-input v-model="form.credential" />
            </el-form-item>
          </el-col>
          <el-col :span="16">
            <el-form-item label="幂等键">
              <el-input v-model="form.idempotencyKey" class="mono">
                <template #append>
                  <el-button @click="form.idempotencyKey = newIdempotencyKey()">重新生成</el-button>
                </template>
              </el-input>
            </el-form-item>
          </el-col>
          <el-col :span="8" class="submit-col">
            <el-button type="primary" :loading="submitting" @click="submit">提交支付</el-button>
          </el-col>
        </el-row>
      </el-form>
    </div>

    <div class="section-card list-card">
      <div class="card-title">本次会话的支付</div>
      <el-table :data="paymentsStore.items" empty-text="还没有支付。提交一笔测试支付后会显示在这里。" @row-click="(row: any) => openDetail(row.id)">
        <el-table-column prop="id" label="ID" width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="mono">{{ row.id }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="merchant" label="商户" min-width="160" />
        <el-table-column label="金额" width="130">
          <template #default="{ row }">{{ row.amount }} {{ row.currency }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <StatusTag :status="row.status" />
          </template>
        </el-table-column>
        <el-table-column prop="protocolReference" label="协议引用" min-width="140">
          <template #default="{ row }">
            <span class="mono muted">{{ row.protocolReference ?? '—' }}</span>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.card-title {
  font-weight: 600;
  margin-bottom: 16px;
}

.create-form {
  max-width: 1000px;
}

.submit-col {
  display: flex;
  align-items: flex-start;
  padding-top: 4px;
}

.list-card {
  margin-top: 16px;
}
</style>
