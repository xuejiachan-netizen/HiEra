<script setup lang="ts">
import { onMounted, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage } from 'element-plus'
import { approvalsApi } from '@/api/approvals'
import { paymentsApi } from '@/api/payments'
import { useAuthStore } from '@/stores/auth'
import type { ApprovalTask } from '@/types'

const auth = useAuthStore()
const tasks = ref<ApprovalTask[]>([])
const loading = ref(false)
const active = ref<ApprovalTask | null>(null)
const comment = ref('')
const deciding = ref(false)

async function load() {
  loading.value = true
  try {
    tasks.value = await approvalsApi.pending()
  } finally {
    loading.value = false
  }
}

function open(task: ApprovalTask) {
  active.value = task
  comment.value = ''
}

async function decide(decision: 'approve' | 'reject') {
  if (!active.value) return
  deciding.value = true
  try {
    const body = { approver: auth.user, comment: comment.value }
    if (decision === 'approve') {
      await paymentsApi.approve(active.value.paymentId, body)
      ElMessage.success('已通过并执行')
    } else {
      await paymentsApi.reject(active.value.paymentId, body)
      ElMessage.info('已拒绝')
    }
    active.value = null
    await load()
  } finally {
    deciding.value = false
  }
}

function remaining(expiresAt: string): string {
  const diff = dayjs(expiresAt).diff(dayjs(), 'minute')
  return diff > 0 ? `剩余 ${diff} 分钟` : '已超时'
}

onMounted(load)
</script>

<template>
  <div class="section-card" v-loading="loading">
    <div class="toolbar">
      <span class="card-title">待审批队列</span>
      <el-button size="small" @click="load">刷新</el-button>
    </div>

    <el-table :data="tasks" empty-text="没有待审批的任务" @row-click="open">
      <el-table-column label="金额/理由" min-width="300">
        <template #default="{ row }">{{ row.reason }}</template>
      </el-table-column>
      <el-table-column label="审批人" width="180">
        <template #default="{ row }">
          <el-tag v-for="person in row.approvers" :key="person" size="small" class="approver-tag">{{ person }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="到期" width="220">
        <template #default="{ row }">
          <div>{{ dayjs(row.expiresAt).format('MM-DD HH:mm') }}</div>
          <div class="muted">{{ remaining(row.expiresAt) }}</div>
        </template>
      </el-table-column>
      <el-table-column width="120">
        <template #default="{ row }">
          <el-button size="small" type="primary" plain @click.stop="open(row)">处理</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-drawer :model-value="active !== null" title="审批详情" size="480px" @close="active = null">
      <template v-if="active">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="支付 ID">
            <span class="mono">{{ active.paymentId }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="理由">{{ active.reason }}</el-descriptions-item>
          <el-descriptions-item label="审批人">{{ active.approvers.join(', ') }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ dayjs(active.createdAt).format('YYYY-MM-DD HH:mm:ss') }}</el-descriptions-item>
          <el-descriptions-item label="到期时间">{{ dayjs(active.expiresAt).format('YYYY-MM-DD HH:mm:ss') }}</el-descriptions-item>
        </el-descriptions>

        <el-input v-model="comment" type="textarea" :rows="3" placeholder="审批备注" class="comment" />

        <div class="actions">
          <el-button type="primary" :loading="deciding" :disabled="!auth.canApprove" @click="decide('approve')">通过</el-button>
          <el-button type="danger" plain :loading="deciding" :disabled="!auth.canApprove" @click="decide('reject')">拒绝</el-button>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.card-title {
  font-weight: 600;
}

.approver-tag {
  margin-right: 4px;
}

.comment {
  margin-top: 16px;
}

.actions {
  margin-top: 16px;
  display: flex;
  gap: 8px;
}
</style>
