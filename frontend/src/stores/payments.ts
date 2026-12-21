import { defineStore } from 'pinia'
import { paymentsApi } from '@/api/payments'
import type { PaymentView } from '@/types'

/** Keeps the most recently created/fetched payments so list and detail views stay in sync. */
export const usePaymentsStore = defineStore('payments', {
  state: () => ({
    items: [] as PaymentView[],
    loading: false,
  }),
  getters: {
    byId: (state) => (id: string) => state.items.find((item) => item.id === id),
  },
  actions: {
    upsert(payment: PaymentView) {
      const index = this.items.findIndex((item) => item.id === payment.id)
      if (index >= 0) {
        this.items[index] = payment
      } else {
        this.items.unshift(payment)
      }
    },
    async load(id: string) {
      this.loading = true
      try {
        this.upsert(await paymentsApi.get(id))
      } finally {
        this.loading = false
      }
    },
  },
})
