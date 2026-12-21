<script setup lang="ts">
import { ref } from 'vue'
import { ledgerApi } from '@/api/approvals'
import type { LedgerEvent } from '@/types'
import LedgerTrail from '@/components/payment/LedgerTrail.vue'

const paymentId = ref('')
const events = ref<LedgerEvent[]>([])
const loading = ref(false)
const chainIntact = ref<boolean | null>(null)

async function search() {
  if (!paymentId.value.trim()) return
  loading.value = true
  try {
    events.value = await ledgerApi.eventsFor(paymentId.value.trim())
  } finally {
    loading.value = false
  }
}

async function verify() {
  const health = await ledgerApi.health()
  chainIntact.value = health.chainIntact
}
</script>

<template>
  <div class="section-card">
    <div class="toolbar">
      <el-input v-model="paymentId" placeholder="输入支付 ID 检索账本" class="search" @keyup.enter="search" />
      <el-button type="primary" :loading="loading" @click="search">检索</el-button>
      <el-button @click="verify">校验链完整性</el-button>
      <el-tag v-if="chainIntact !== null" :type="chainIntact ? 'success' : 'danger'">
        {{ chainIntact ? '链完整' : '链已损坏' }}
      </el-tag>
    </div>

    <LedgerTrail :events="events" />
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 20px;
}

.search {
  max-width: 420px;
}
</style>
