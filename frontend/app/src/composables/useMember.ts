import { useApi } from '@/composables/useApi'
import { useAuthStore } from '@/stores/auth'
import { HttpError } from '@/types/auth'
import type { MyProfile, UpdateProfilePayload, UpdateProfileResult } from '@/types/member'

const DEFAULT_FETCH_ERROR = '내 정보를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.'
const DEFAULT_UPDATE_ERROR = '프로필 수정 중 문제가 발생했어요. 잠시 후 다시 시도해 주세요.'
const DEFAULT_WITHDRAW_ERROR = '회원 탈퇴 중 문제가 발생했어요. 잠시 후 다시 시도해 주세요.'

export function useMember() {
  const { loading, error, request } = useApi()
  const authStore = useAuthStore()

  function reset() {
    error.value = ''
  }

  function fetchMe(): Promise<MyProfile> {
    return request('/api/members/me', {
      method: 'GET',
    }, DEFAULT_FETCH_ERROR)
  }

  async function updateProfile(payload: UpdateProfilePayload): Promise<UpdateProfileResult> {
    const formData = new FormData()
    if (payload.nickname !== undefined) {
      formData.append('nickname', payload.nickname)
    }
    if (payload.profileImage) {
      formData.append('profileImage', payload.profileImage)
    }

    try {
      const data = await request<UpdateProfileResult>('/api/members/me', {
        method: 'PATCH',
        body: formData,
      }, DEFAULT_UPDATE_ERROR)
      authStore.patchUser({
        nickname: data.nickname,
        profileImageUrl: data.profileImageUrl,
      })
      return data
    } catch (e) {
      if (e instanceof HttpError && e.field) error.value = ''
      throw e
    }
  }

  async function withdraw(): Promise<void> {
    await request<void>('/api/members/me', {
      method: 'DELETE',
    }, DEFAULT_WITHDRAW_ERROR)
    authStore.clearSession()
  }

  return {
    loading,
    error,
    fetchMe,
    updateProfile,
    withdraw,
    reset,
  }
}
