import { useApi } from '@/composables/useApi'
import type { PageResponse } from '@/types/post'
import type { ChargeConfirmPayload, ChargeReady, PointLedger, WalletBalance } from '@/types/wallet'

export function useWallet() {
  const { loading, error, request } = useApi()

  function fetchBalance(): Promise<WalletBalance> {
    return request('/api/wallet/me', {
      method: 'GET',
    }, '포인트 잔액을 불러오지 못했어요.')
  }

  function charge(amount: number, pgPaymentKey?: string): Promise<WalletBalance> {
    return request('/api/wallet/charge', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ amount, pgPaymentKey }),
    }, '포인트 충전에 실패했어요.')
  }

  function prepareCharge(amount: number): Promise<ChargeReady> {
    return request('/api/wallet/charges', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ amount }),
    }, '충전 주문을 만들지 못했어요.')
  }

  function confirmCharge(payload: ChargeConfirmPayload): Promise<WalletBalance> {
    return request('/api/wallet/charges/confirm', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    }, '포인트 충전에 실패했어요.')
  }

  function fetchLedger(page = 0, size = 20): Promise<PageResponse<PointLedger>> {
    return request(`/api/wallet/me/ledger?page=${page}&size=${size}`, {
      method: 'GET',
    }, '포인트 내역을 불러오지 못했어요.')
  }

  return { loading, error, fetchBalance, charge, prepareCharge, confirmCharge, fetchLedger }
}
