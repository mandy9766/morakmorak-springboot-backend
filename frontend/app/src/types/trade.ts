/**
 * src/types/trade.ts
 * 거래 완료/취소 API 타입 — TradeCompleteView, useTrade가 공유.
 */
export type TradeCancelReason =
  | 'BUYER_REQUESTED'
  | 'SELLER_REQUESTED'
  | 'MUTUAL_AGREEMENT'
  | 'NO_SHOW'
  | 'ETC'

export interface TradeCancelPayload {
  reason: TradeCancelReason
  detail?: string
}

export const TRADE_CANCEL_REASON_LABEL: Record<TradeCancelReason, string> = {
  BUYER_REQUESTED: '구매자 요청',
  SELLER_REQUESTED: '판매자 요청',
  MUTUAL_AGREEMENT: '상호 합의',
  NO_SHOW: '노쇼',
  ETC: '기타',
}
