import { defineStore } from 'pinia'

export type Role = 'ADMIN' | 'DEVELOPER' | 'APPROVER' | 'AUDITOR'

/**
 * Session state. Until OIDC is wired up the role and tenant can be picked in the UI
 * so every screen can be exercised locally.
 */
export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: 'local-user',
    role: 'ADMIN' as Role,
    tenantId: 'demo',
    environment: 'SANDBOX' as 'SANDBOX' | 'PRODUCTION',
  }),
  getters: {
    canApprove: (state) => state.role === 'ADMIN' || state.role === 'APPROVER',
    canConfigure: (state) => state.role === 'ADMIN',
    canAudit: (state) => state.role === 'ADMIN' || state.role === 'AUDITOR',
  },
  actions: {
    setRole(role: Role) {
      this.role = role
    },
    setTenant(tenantId: string) {
      this.tenantId = tenantId
    },
    toggleEnvironment() {
      this.environment = this.environment === 'SANDBOX' ? 'PRODUCTION' : 'SANDBOX'
    },
  },
})
