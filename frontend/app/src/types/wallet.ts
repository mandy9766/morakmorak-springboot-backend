export interface WalletBalance {
  available: number
  held: number
  total: number
}

export interface ChargeReady {
  chargeId: number
  amount: number
  orderId: string
  orderName: string
  pgProvider: string
  clientKey: string
  customerKey: string
}

export interface ChargeConfirmPayload {
  paymentKey: string
  orderId: string
  amount: number
}

export type PointLedgerType = 'DEPOSIT' | 'HOLD' | 'RELEASE' | 'SETTLE' | 'BUYNOW'

export interface PointLedger {
  ledgerId: number
  type: PointLedgerType
  amount: number
  signedAmount: number
  direction: 'IN' | 'OUT' | 'NEUTRAL'
  refType: string | null
  refId: number | null
  createdAt: string
}
