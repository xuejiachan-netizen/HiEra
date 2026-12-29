import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      component: () => import('@/components/layout/AppShell.vue'),
      children: [
        { path: '', name: 'storefront', component: () => import('@/views/ecommerce/StorefrontView.vue'), meta: { title: '商城' } },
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
