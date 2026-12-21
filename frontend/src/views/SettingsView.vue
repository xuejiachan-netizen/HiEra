<script setup lang="ts">
import { reactive } from 'vue'
import { ElMessage } from 'element-plus'

const settings = reactive({
  emailNotify: true,
  webhookUrl: 'https://hooks.example.com/hiera',
  slackNotify: false,
  language: 'zh-CN',
  density: 'comfortable',
})

function save() {
  ElMessage.success('已保存（本地）')
}
</script>

<template>
  <div class="section-card">
    <div class="card-title">通知与偏好</div>
    <el-form :model="settings" label-width="140px" class="settings-form">
      <el-form-item label="邮件通知">
        <el-switch v-model="settings.emailNotify" />
      </el-form-item>
      <el-form-item label="Webhook 地址">
        <el-input v-model="settings.webhookUrl" />
      </el-form-item>
      <el-form-item label="Slack 通知">
        <el-switch v-model="settings.slackNotify" />
      </el-form-item>
      <el-form-item label="语言">
        <el-select v-model="settings.language" style="width: 200px">
          <el-option label="中文" value="zh-CN" />
          <el-option label="English" value="en-US" />
        </el-select>
      </el-form-item>
      <el-form-item label="表格密度">
        <el-radio-group v-model="settings.density">
          <el-radio value="comfortable">舒适</el-radio>
          <el-radio value="compact">紧凑</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="save">保存</el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<style scoped>
.card-title {
  font-weight: 600;
  margin-bottom: 12px;
}

.settings-form {
  max-width: 640px;
}
</style>
