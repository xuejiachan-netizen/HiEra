<script setup lang="ts">
// v0.1: the agent management endpoint (GET /v1/agents) is planned on the backend.
// This view shows representative data so the layout and interactions can be reviewed.
const agents = [
  {
    id: 'agent-1',
    name: 'Procurement Assistant',
    status: 'ACTIVE',
    sessions: 12,
    tools: ['web-search', 'create-payment', 'read-policy'],
  },
  {
    id: 'agent-2',
    name: 'Customer Refund Bot',
    status: 'ACTIVE',
    sessions: 34,
    tools: ['lookup-order', 'issue-refund'],
  },
  {
    id: 'agent-3',
    name: 'Data Pipeline Runner',
    status: 'PAUSED',
    sessions: 0,
    tools: ['run-job'],
  },
]
</script>

<template>
  <div class="section-card">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="Agent 管理接口待后端提供（GET /v1/agents），当前展示示例数据。"
    />
    <el-table :data="agents" class="agent-table">
      <el-table-column prop="name" label="名称" min-width="180" />
      <el-table-column prop="id" label="ID" width="120">
        <template #default="{ row }">
          <span class="mono">{{ row.id }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="120">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="sessions" label="活跃会话" width="110" />
      <el-table-column label="允许工具" min-width="220">
        <template #default="{ row }">
          <el-tag v-for="tool in row.tools" :key="tool" size="small" effect="plain" class="tool-tag">{{ tool }}</el-tag>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<style scoped>
.agent-table {
  margin-top: 16px;
}

.tool-tag {
  margin-right: 4px;
}
</style>
