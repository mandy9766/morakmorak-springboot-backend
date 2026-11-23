import { useApi } from '@/composables/useApi'
import type { TradeCancelPayload } from '@/types/trade'

export function useTrade() {
  const { loading, error, request } = useApi()

  function completeTrade(tradeId: number): Promise<void> {
    return request(`/api/trades/${tradeId}/complete`, {
      method: 'PATCH',
    }, '구매 확정에 실패했어요.')
  }

  function cancelTrade(tradeId: number, payload: TradeCancelPayload): Promise<void> {
    return request(`/api/trades/${tradeId}/cancel`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    }, '거래 취소에 실패했어요.')
  }

  return { loading, error, completeTrade, cancelTrade }
}
