<script setup lang="ts">
import { useRoute } from 'vue-router'
import SideNav from './SideNav.vue'
import TopBar from './TopBar.vue'

const route = useRoute()
</script>

<template>
  <el-container class="shell">
    <el-aside width="220px" class="shell-aside">
      <SideNav />
    </el-aside>
    <el-container>
      <el-header class="shell-header">
        <TopBar />
      </el-header>
      <el-main class="shell-main">
        <div class="page-header">
          <h1 class="page-title">{{ route.meta.title }}</h1>
        </div>
        <RouterView />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.shell {
  height: 100%;
}

.shell-aside {
  background: #0f172a;
  color: #cbd5e1;
  overflow: hidden;
}

.shell-header {
  background: var(--hiera-panel);
  border-bottom: 1px solid var(--hiera-border);
  display: flex;
  align-items: center;
  padding: 0 20px;
}

.shell-main {
  padding: 20px;
  overflow-y: auto;
}

.page-header {
  margin-bottom: 16px;
}
</style>
