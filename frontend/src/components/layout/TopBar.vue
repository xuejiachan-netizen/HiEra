<script setup lang="ts">
import { useAuthStore, type Role } from '@/stores/auth'

const auth = useAuthStore()
const roles: { value: Role; label: string }[] = [
  { value: 'ADMIN', label: '管理员' },
  { value: 'DEVELOPER', label: '开发者' },
  { value: 'APPROVER', label: '审批人' },
  { value: 'AUDITOR', label: '审计员' },
]
</script>

<template>
  <div class="topbar">
    <div class="topbar-left">
      <el-tag :type="auth.environment === 'SANDBOX' ? 'warning' : 'danger'" effect="plain" size="small">
        {{ auth.environment === 'SANDBOX' ? 'Sandbox' : 'Production' }}
      </el-tag>
      <el-select v-model="auth.tenantId" size="small" style="width: 140px" @change="auth.setTenant">
        <el-option label="demo" value="demo" />
        <el-option label="acme" value="acme" />
      </el-select>
    </div>
    <div class="topbar-right">
      <span class="muted">角色</span>
      <el-select :model-value="auth.role" size="small" style="width: 120px" @change="(value: Role) => auth.setRole(value)">
        <el-option v-for="role in roles" :key="role.value" :label="role.label" :value="role.value" />
      </el-select>
      <el-avatar :size="28">{{ auth.user.slice(0, 1).toUpperCase() }}</el-avatar>
    </div>
  </div>
</template>

<style scoped>
.topbar {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.topbar-left,
.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
}
</style>
