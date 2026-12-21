<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

// v0.1: policy persistence endpoint is planned (GET/PUT /v1/policies).
// The form mirrors the backend Policy model so it can be wired up unchanged.
const policy = reactive({
  maxPerTransaction: '100.00',
  dailyLimit: '1000.00',
  monthlyLimit: '10000.00',
  merchantAllowlist: ['api.openai.com', 'stripe.com', '*.amazonaws.com'],
  approvalRequiredAbove: '50.00',
  approvers: ['team-finance'],
  approvalTimeoutSeconds: 7200,
  escalateOnTimeout: true,
})

const yaml = ref(`tenant: demo
version: 1
rules:
  - name: default
    max_per_txn: 100 USD
    daily_limit: 1000 USD
    monthly_limit: 10000 USD
    merchant_allowlist: ["api.openai.com", "stripe.com", "*.amazonaws.com"]
    approval_required_above: 50 USD
    approvers: [team-finance]
    timeout: 2h
    on_timeout: escalate`)

const newMerchant = ref('')

function addMerchant() {
  const value = newMerchant.value.trim()
  if (value && !policy.merchantAllowlist.includes(value)) {
    policy.merchantAllowlist.push(value)
  }
  newMerchant.value = ''
}

function removeMerchant(merchant: string) {
  policy.merchantAllowlist = policy.merchantAllowlist.filter((item) => item !== merchant)
}

function save() {
  ElMessage.info('策略保存接口尚未接入后端（规划中），当前仅作预览。')
}
</script>

<template>
  <div class="policies">
    <div class="section-card">
      <div class="card-title">策略（租户 {{ auth.tenantId }}）</div>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="策略持久化接口待后端提供（GET/PUT /v1/policies）。表单与后端 Policy 模型保持一致，接口就绪后可直接对接。"
      />
      <el-form :model="policy" label-width="150px" class="policy-form">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="单笔上限 (USD)">
              <el-input v-model="policy.maxPerTransaction" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="审批阈值 (USD)">
              <el-input v-model="policy.approvalRequiredAbove" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="日额度 (USD)">
              <el-input v-model="policy.dailyLimit" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="月额度 (USD)">
              <el-input v-model="policy.monthlyLimit" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="商户白名单">
          <div class="chips">
            <el-tag
              v-for="merchant in policy.merchantAllowlist"
              :key="merchant"
              closable
              size="small"
              @close="removeMerchant(merchant)"
            >
              {{ merchant }}
            </el-tag>
            <el-input
              v-model="newMerchant"
              size="small"
              placeholder="新增商户，回车确认"
              class="chip-input"
              @keyup.enter="addMerchant"
            />
          </div>
        </el-form-item>

        <el-form-item label="审批人">
          <el-select v-model="policy.approvers" multiple allow-create filterable default-first-option style="width: 320px">
            <el-option label="team-finance" value="team-finance" />
            <el-option label="team-security" value="team-security" />
          </el-select>
        </el-form-item>

        <el-form-item label="审批超时 (秒)">
          <el-input-number v-model="policy.approvalTimeoutSeconds" :min="60" :step="600" />
        </el-form-item>
        <el-form-item label="超时后升级">
          <el-switch v-model="policy.escalateOnTimeout" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :disabled="!auth.canConfigure" @click="save">保存策略</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="section-card yaml-card">
      <div class="card-title">YAML 视图</div>
      <el-input v-model="yaml" type="textarea" :rows="16" class="mono" />
    </div>
  </div>
</template>

<style scoped>
.card-title {
  font-weight: 600;
  margin-bottom: 12px;
}

.policy-form {
  margin-top: 16px;
  max-width: 1000px;
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}

.chip-input {
  width: 220px;
}

.yaml-card {
  margin-top: 16px;
}
</style>
