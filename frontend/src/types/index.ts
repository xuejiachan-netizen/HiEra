// Types mirroring the backend REST contract (see docs/frontend-requirements.md §4).

export type PaymentStatus =
  | 'PENDING'
  | 'DECIDED'
  | 'AWAITING_APPROVAL'
  | 'EXECUTING'
  | 'SUCCEEDED'
  | 'FAILED'
  | 'REJECTED'
  | 'EXPIRED'

export interface PaymentView {
  id: string
  tenantId: string
  agentId: string
  merchant: string
  amount: string
  currency: string
  purpose: string
  status: PaymentStatus
  approvalTaskId: string | null
  protocolReference: string | null
  failureReason: string | null
}

export interface CreatePaymentRequest {
  tenantId: string
  agentId: string
  merchant: string
  amount: string
  currency: string
  purpose: string
  idempotencyKey: string
  mandateId: string
  credential: string
}

export interface ApprovalDecision {
  approver: string
  comment: string
}

export type ApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'EXPIRED'

export interface ApprovalTask {
  id: string
  paymentId: string
  tenantId: string
  reason: string
  approvers: string[]
  createdAt: string
  expiresAt: string
  status: ApprovalStatus
  decidedBy: string | null
  comment: string | null
  decidedAt: string | null
}

export type LedgerEventType =
  | 'MANDATE_VERIFIED'
  | 'POLICY_EVALUATED'
  | 'APPROVAL_REQUESTED'
  | 'APPROVED'
  | 'REJECTED'
  | 'PAYMENT_SUBMITTED'
  | 'PAYMENT_SETTLED'
  | 'PAYMENT_FAILED'
  | 'RECONCILED'
  | 'POLICY_CHANGED'
  | 'KEY_ROTATED'

export interface LedgerEvent {
  sequence: number
  paymentId: string
  tenantId: string
  type: LedgerEventType
  occurredAt: string
  attributes: Record<string, string>
  previousHash: string
  hash: string
}

export interface ApiError {
  code: string
  message: string
}

export interface LedgerHealth {
  chainIntact: boolean
}
