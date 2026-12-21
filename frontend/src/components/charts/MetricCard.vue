<script setup lang="ts">
defineProps<{
  label: string
  value: string | number
  hint?: string
  tone?: 'default' | 'success' | 'warning' | 'danger'
}>()
</script>

<template>
  <div class="metric" :class="`tone-${tone ?? 'default'}`">
    <div class="metric-label">{{ label }}</div>
    <div class="metric-value">{{ value }}</div>
    <div v-if="hint" class="metric-hint muted">{{ hint }}</div>
  </div>
</template>

<style scoped>
.metric {
  background: var(--hiera-panel);
  border: 1px solid var(--hiera-border);
  border-radius: 10px;
  padding: 16px;
}

.metric-label {
  font-size: 13px;
  color: var(--hiera-muted);
}

.metric-value {
  font-size: 26px;
  font-weight: 600;
  margin-top: 6px;
}

.metric-hint {
  font-size: 12px;
  margin-top: 4px;
}

.tone-success .metric-value {
  color: #16a34a;
}

.tone-warning .metric-value {
  color: #d97706;
}

.tone-danger .metric-value {
  color: #dc2626;
}
</style>
