<script setup lang="ts">
import dayjs from 'dayjs'
import type { LedgerEvent } from '@/types'

defineProps<{ events: LedgerEvent[] }>()

const typeLabels: Record<string, string> = {
  MANDATE_VERIFIED: 'Mandate 校验',
  POLICY_EVALUATED: '策略评估',
  APPROVAL_REQUESTED: '发起审批',
  APPROVED: '审批通过',
  REJECTED: '拒绝',
  PAYMENT_SUBMITTED: '提交支付',
  PAYMENT_SETTLED: '支付结算',
  PAYMENT_FAILED: '支付失败',
  RECONCILED: '对账',
  POLICY_CHANGED: '策略变更',
  KEY_ROTATED: '密钥轮换',
}

function shortHash(hash: string): string {
  return hash.slice(0, 10)
}
</script>

<template>
  <el-timeline v-if="events.length">
    <el-timeline-item
      v-for="event in events"
      :key="event.sequence"
      :timestamp="dayjs(event.occurredAt).format('YYYY-MM-DD HH:mm:ss')"
      placement="top"
    >
      <div class="event">
        <div class="event-head">
          <el-tag size="small" effect="plain">#{{ event.sequence }}</el-tag>
          <strong>{{ typeLabels[event.type] ?? event.type }}</strong>
        </div>
        <div v-if="Object.keys(event.attributes).length" class="event-attrs">
          <span v-for="(value, key) in event.attributes" :key="key" class="attr">
            <span class="muted">{{ key }}:</span> {{ value }}
          </span>
        </div>
        <div class="event-hash mono muted">hash {{ shortHash(event.hash) }} ← {{ shortHash(event.previousHash) }}</div>
      </div>
    </el-timeline-item>
  </el-timeline>
  <el-empty v-else description="暂无账本事件" :image-size="60" />
</template>

<style scoped>
.event-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.event-attrs {
  margin-top: 4px;
  display: flex;
  flex-wrap: wrap;
  gap: 4px 12px;
  font-size: 13px;
}

.attr {
  word-break: break-all;
}

.event-hash {
  margin-top: 4px;
  font-size: 12px;
}
</style>
