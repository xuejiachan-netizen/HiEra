import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      component: () => import('@/components/layout/AppShell.vue'),
      children: [
        { path: '', name: 'dashboard', component: () => import('@/views/DashboardView.vue'), meta: { title: '仪表盘' } },
        { path: 'payments', name: 'payments', component: () => import('@/views/PaymentsView.vue'), meta: { title: '支付' } },
        {
          path: 'payments/:id',
          name: 'payment-detail',
          component: () => import('@/views/PaymentDetailView.vue'),
          meta: { title: '支付详情' },
        },
        { path: 'approvals', name: 'approvals', component: () => import('@/views/ApprovalsView.vue'), meta: { title: '审批' } },
        { path: 'policies', name: 'policies', component: () => import('@/views/PoliciesView.vue'), meta: { title: '策略' } },
        { path: 'ledger', name: 'ledger', component: () => import('@/views/LedgerView.vue'), meta: { title: '账本' } },
        { path: 'agents', name: 'agents', component: () => import('@/views/AgentsView.vue'), meta: { title: 'Agent' } },
        { path: 'tenancy', name: 'tenancy', component: () => import('@/views/TenancyView.vue'), meta: { title: '租户与权限' } },
        { path: 'settings', name: 'settings', component: () => import('@/views/SettingsView.vue'), meta: { title: '设置' } },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.afterEach((to) => {
  const title = (to.meta.title as string | undefined) ?? 'HiEra'
  document.title = `${title} · HiEra`
})

export default router
