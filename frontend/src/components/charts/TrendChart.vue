<script setup lang="ts">
import { computed } from 'vue'
import VChart from 'vue-echarts'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart, LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'

use([CanvasRenderer, LineChart, BarChart, GridComponent, TooltipComponent, LegendComponent])

const props = defineProps<{
  title: string
  categories: string[]
  series: { name: string; data: number[] }[]
  type?: 'line' | 'bar'
}>()

const option = computed(() => ({
  tooltip: { trigger: 'axis' },
  legend: { bottom: 0 },
  grid: { left: 40, right: 20, top: 24, bottom: 40 },
  xAxis: { type: 'category', data: props.categories },
  yAxis: { type: 'value' },
  series: props.series.map((s) => ({
    name: s.name,
    type: props.type ?? 'line',
    smooth: true,
    data: s.data,
  })),
}))
</script>

<template>
  <div class="chart-card">
    <div class="chart-title">{{ title }}</div>
    <VChart class="chart" :option="option" autoresize />
  </div>
</template>

<style scoped>
.chart-card {
  background: var(--hiera-panel);
  border: 1px solid var(--hiera-border);
  border-radius: 10px;
  padding: 16px;
}

.chart-title {
  font-weight: 600;
  margin-bottom: 8px;
}

.chart {
  height: 260px;
}
</style>
