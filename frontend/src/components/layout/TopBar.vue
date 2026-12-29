<script setup lang="ts">
import { buyerId } from '@/api/ecommerce'
</script>

<template>
  <div class="topbar">
    <div class="topbar-left">
      <el-tag type="warning" effect="plain" size="small">P1 交易闭环</el-tag>
      <span class="muted">PostgreSQL 18 + Redis 8 + MyBatis-Plus 3.5.19</span>
    </div>
    <div class="topbar-right">
      <span class="muted">买家</span>
      <el-tag size="small" effect="plain">{{ buyerId() }}</el-tag>
    </div>
  </div>
</template>

<style scoped>
.topbar { width: 100%; display: flex; align-items: center; justify-content: space-between; }
.topbar-left, .topbar-right { display: flex; align-items: center; gap: 10px; }
</style>
