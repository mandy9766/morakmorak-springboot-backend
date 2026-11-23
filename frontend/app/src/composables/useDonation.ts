import { useApi } from '@/composables/useApi'
import { apiFetch } from '@/lib/apiClient'
import { useAuthStore } from '@/stores/auth'
import type { ShareApplicant, ShareApplicationResponse } from '@/types/donation'

export function useDonation() {
  const { loading, error, request } = useApi()
  const authStore = useAuthStore()

  function apply(postId: number, message?: string): Promise<ShareApplicationResponse> {
    return request(`/api/posts/${postId}/share-applications`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ message: message?.trim() || null }),
    }, '나눔 신청에 실패했어요.')
  }

  async function checkApplied(postId: number): Promise<boolean> {
    try {
      if (!authStore.isAuthenticated) return false
      const data = await apiFetch<{ totalElements?: number }>(
        `/api/members/me/share-applications?postId=${postId}&size=1`,
        { method: 'GET' },
        '나눔 신청 여부를 확인하지 못했어요.',
      )
      return (data?.totalElements ?? 0) > 0
    } catch {
      return false
    }
  }

  function fetchApplicants(postId: number): Promise<ShareApplicant[]> {
    return request(`/api/posts/${postId}/share-applications`, {
      method: 'GET',
    }, '신청자 목록을 불러오지 못했어요.')
  }

  function selectApplicant(postId: number, applicationId: number): Promise<void> {
    return request(`/api/posts/${postId}/share-applications/${applicationId}/select`, {
      method: 'POST',
    }, '신청자를 선택하지 못했어요.')
  }

  function cancelDonation(tradeId: number): Promise<void> {
    return request(`/api/trades/${tradeId}/cancel`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ reason: 'SELLER_REQUESTED' }),
    }, '나눔 취소에 실패했어요.')
  }

  function completeDonation(postId: number): Promise<void> {
    return request(`/api/posts/${postId}/share/complete`, {
      method: 'PATCH',
    }, '나눔 완료 처리에 실패했어요.')
  }

  return {
    loading,
    error,
    apply,
    checkApplied,
    fetchApplicants,
    selectApplicant,
    cancelDonation,
    completeDonation,
  }
}
