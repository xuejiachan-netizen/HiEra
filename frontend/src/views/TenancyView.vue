<script setup lang="ts">
import { reactive } from 'vue'
import { useAuthStore, type Role } from '@/stores/auth'

const auth = useAuthStore()

const members = reactive<{ name: string; role: Role }[]>([
  { name: 'alice', role: 'ADMIN' },
  { name: 'bob', role: 'APPROVER' },
  { name: 'carol', role: 'DEVELOPER' },
  { name: 'dave', role: 'AUDITOR' },
])

const apiKeys = reactive([
  { id: 'key_1', prefix: 'hk_live_7f3a', created: '2026-11-30', lastUsed: '2026-12-11' },
  { id: 'key_2', prefix: 'hk_test_2c9d', created: '2026-11-15', lastUsed: '2026-12-10' },
])

const roleLabels: Record<Role, string> = {
  ADMIN: '管理员',
  DEVELOPER: '开发者',
  APPROVER: '审批人',
  AUDITOR: '审计员',
}
</script>

<template>
  <div class="tenancy">
    <div class="section-card">
      <div class="card-title">租户</div>
      <el-radio-group :model-value="auth.tenantId" @change="(value: string) => auth.setTenant(value)">
        <el-radio-button value="demo">demo</el-radio-button>
        <el-radio-button value="acme">acme</el-radio-button>
      </el-radio-group>
    </div>

    <div class="section-card">
      <div class="card-title">成员与角色</div>
      <el-table :data="members">
        <el-table-column prop="name" label="成员" width="180">
          <template #default="{ row }">
            <el-avatar :size="22" class="avatar">{{ row.name.slice(0, 1).toUpperCase() }}</el-avatar>
            {{ row.name }}
          </template>
        </el-table-column>
        <el-table-column label="角色" width="220">
          <template #default="{ row }">
            <el-select v-model="row.role" size="small" :disabled="!auth.canConfigure">
              <el-option v-for="(label, value) in roleLabels" :key="value" :label="label" :value="value" />
            </el-select>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="section-card">
      <div class="card-title">API Key</div>
      <el-table :data="apiKeys">
        <el-table-column label="前缀" width="200">
          <template #default="{ row }">
            <span class="mono">{{ row.prefix }}…</span>
          </template>
        </el-table-column>
        <el-table-column prop="created" label="创建时间" width="160" />
        <el-table-column prop="lastUsed" label="最近使用" width="160" />
        <el-table-column width="160">
          <template #default>
            <el-button size="small" plain :disabled="!auth.canConfigure">轮换</el-button>
            <el-button size="small" type="danger" plain :disabled="!auth.canConfigure">吊销</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.tenancy {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.card-title {
  font-weight: 600;
  margin-bottom: 12px;
}

.avatar {
  margin-right: 8px;
  vertical-align: middle;
}
</style>
