import { ref } from 'vue'
import { apiFetch } from '@/lib/apiClient'
import { HttpError } from '@/types/auth'

export function useApi() {
  const loading = ref(false)
  const error = ref('')

  async function request<T>(
    input: string,
    init: Omit<RequestInit, 'headers'> & { headers?: HeadersInit } = {},
    fallback = '요청을 처리하지 못했어요.',
  ): Promise<T> {
    loading.value = true
    error.value = ''
    try {
      return await apiFetch<T>(input, init, fallback)
    } catch (e) {
      error.value = e instanceof HttpError ? e.message : fallback
      throw e
    } finally {
      loading.value = false
    }
  }

  return { loading, error, request }
}
