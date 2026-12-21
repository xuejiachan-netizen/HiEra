import { http } from './http'
import type { ApprovalTask, LedgerEvent, LedgerHealth } from '@/types'

export const approvalsApi = {
  async pending(): Promise<ApprovalTask[]> {
    const { data } = await http.get<ApprovalTask[]>('/v1/approvals/pending')
    return data
  },
}

export const ledgerApi = {
  async eventsFor(paymentId: string): Promise<LedgerEvent[]> {
    const { data } = await http.get<LedgerEvent[]>(`/v1/ledger/${paymentId}`)
    return data
  },

  async health(): Promise<LedgerHealth> {
    const { data } = await http.get<LedgerHealth>('/v1/ledger/health')
    return data
  },
}
