import { http } from './http'
import type { ApprovalDecision, CreatePaymentRequest, PaymentView } from '@/types'

export const paymentsApi = {
  async create(body: CreatePaymentRequest): Promise<PaymentView> {
    const { data } = await http.post<PaymentView>('/v1/payments', body)
    return data
  },

  async get(id: string): Promise<PaymentView> {
    const { data } = await http.get<PaymentView>(`/v1/payments/${id}`)
    return data
  },

  async byIdempotencyKey(key: string): Promise<PaymentView> {
    const { data } = await http.get<PaymentView>('/v1/payments', { params: { idempotencyKey: key } })
    return data
  },

  async approve(id: string, decision: ApprovalDecision): Promise<PaymentView> {
    const { data } = await http.post<PaymentView>(`/v1/payments/${id}/approve`, decision)
    return data
  },

  async reject(id: string, decision: ApprovalDecision): Promise<PaymentView> {
    const { data } = await http.post<PaymentView>(`/v1/payments/${id}/reject`, decision)
    return data
  },
}
