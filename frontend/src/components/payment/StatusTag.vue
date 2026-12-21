<script setup lang="ts">
import { computed } from 'vue'
import type { PaymentStatus } from '@/types'

const props = defineProps<{ status: PaymentStatus }>()

type TagType = 'success' | 'warning' | 'danger' | 'info' | 'primary'

const config: Record<PaymentStatus, { label: string; type: TagType }> = {
  PENDING: { label: '待处理', type: 'info' },
  DECIDED: { label: '已决策', type: 'info' },
  AWAITING_APPROVAL: { label: '待审批', type: 'warning' },
  EXECUTING: { label: '执行中', type: 'primary' },
  SUCCEEDED: { label: '已成功', type: 'success' },
  FAILED: { label: '失败', type: 'danger' },
  REJECTED: { label: '已拒绝', type: 'danger' },
  EXPIRED: { label: '已过期', type: 'info' },
}

const meta = computed(() => config[props.status] ?? { label: props.status, type: 'info' })
</script>

<template>
  <el-tag :type="meta.type" size="small" effect="light">{{ meta.label }}</el-tag>
</template>
