import { useApi } from '@/composables/useApi'
import type { TemperatureHistory, ThanksMessage } from '@/types/temperature'

export function useTemperature() {
  const { loading, error, request } = useApi()

  function fetchTemperatureHistories(): Promise<TemperatureHistory[]> {
    return request('/api/members/me/temperature-histories', {
      method: 'GET',
    }, '온도 이력을 불러오지 못했어요.')
  }

  function fetchReceivedThanks(): Promise<ThanksMessage[]> {
    return request('/api/members/me/thanks-messages', {
      method: 'GET',
    }, '받은 감사 메시지를 불러오지 못했어요.')
  }

  function sendThanksMessage(tradeId: number, content: string): Promise<void> {
    return request(`/api/trades/${tradeId}/thanks`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ content }),
    }, '감사 메시지 전송에 실패했어요.')
  }

  return { loading, error, fetchTemperatureHistories, fetchReceivedThanks, sendThanksMessage }
}
