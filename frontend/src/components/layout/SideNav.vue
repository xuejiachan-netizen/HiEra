<script setup lang="ts">
import { useRoute } from 'vue-router'
import { ShoppingCart, List, Document } from '@element-plus/icons-vue'

const route = useRoute()

const items = [
  { name: 'storefront', label: '商城交易闭环', icon: ShoppingCart },
]

function isActive(name: string): boolean {
  return route.name === name || String(route.name ?? '').startsWith(`${name}-`)
}
</script>

<template>
  <div class="nav">
    <div class="brand">
      <span class="brand-mark">H</span>
      <div>
        <div class="brand-name">HiEra</div>
        <div class="brand-sub">AI 电商系统</div>
      </div>
    </div>
    <ul class="nav-list">
      <li v-for="item in items" :key="item.name">
        <RouterLink :to="{ name: item.name }" class="nav-item" :class="{ active: isActive(item.name) }">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </RouterLink>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.nav { height: 100%; display: flex; flex-direction: column; }
.brand { display: flex; align-items: center; gap: 10px; padding: 18px 16px; border-bottom: 1px solid rgba(148, 163, 184, 0.15); }
.brand-mark { display: inline-flex; align-items: center; justify-content: center; width: 32px; height: 32px; border-radius: 8px; background: var(--hiera-primary); color: #fff; font-weight: 700; }
.brand-name { color: #fff; font-weight: 600; line-height: 1.2; }
.brand-sub { font-size: 12px; color: #94a3b8; }
.nav-list { list-style: none; margin: 0; padding: 8px; flex: 1; }
.nav-item { display: flex; align-items: center; gap: 10px; padding: 10px 12px; border-radius: 8px; color: #cbd5e1; font-size: 14px; margin-bottom: 2px; }
.nav-item:hover { background: rgba(148, 163, 184, 0.12); }
.nav-item.active { background: var(--hiera-primary); color: #fff; }
</style>
