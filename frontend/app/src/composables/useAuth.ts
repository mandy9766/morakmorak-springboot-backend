import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import {
  HttpError,
  type AuthResponse,
  type LoginPayload,
  type LogoutResponse,
  type RegisterPayload,
  type RegisterResponse,
} from '@/types/auth'

const DEFAULT_LOGIN_ERROR = '로그인 중 문제가 발생했어요. 잠시 후 다시 시도해 주세요.'
const DEFAULT_REGISTER_ERROR = '회원가입 중 문제가 발생했어요. 잠시 후 다시 시도해 주세요.'

async function parseResponse<T>(res: Response, fallback: string): Promise<T> {
  if (res.ok) {
    if (res.status === 204) return undefined as T
    return (await res.json()) as T
  }

  let code = 'UNKNOWN_ERROR'
  let message = fallback
  let field: string | undefined

  try {
    const data = await res.json()
    if (typeof data?.code === 'string') code = data.code
    if (typeof data?.message === 'string') message = data.message
    if (typeof data?.field === 'string') field = data.field
  } catch {
    /* Response body can be empty or non-JSON. */
  }

  throw new HttpError(res.status, code, message, field)
}

export function useAuth() {
  const loading = ref(false)
  const error = ref<string>('')
  const authStore = useAuthStore()

  function reset() {
    error.value = ''
  }

  async function login(payload: LoginPayload): Promise<AuthResponse> {
    loading.value = true
    error.value = ''
    try {
      const res = await fetch('/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify(payload),
      })
      const data = await parseResponse<AuthResponse>(res, DEFAULT_LOGIN_ERROR)
      authStore.setSession(data.accessToken, data.refreshToken, data.user)
      return data
    } catch (e) {
      if (e instanceof HttpError) {
        error.value = e.status === 401 && e.message === DEFAULT_LOGIN_ERROR
          ? '이메일 또는 비밀번호가 올바르지 않습니다.'
          : e.message
      } else {
        error.value = DEFAULT_LOGIN_ERROR
      }
      throw e
    } finally {
      loading.value = false
    }
  }

  async function registerMember(payload: RegisterPayload): Promise<RegisterResponse> {
    loading.value = true
    error.value = ''
    try {
      const res = await fetch('/api/auth/signup', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify(payload),
      })
      return await parseResponse<RegisterResponse>(res, DEFAULT_REGISTER_ERROR)
    } catch (e) {
      if (e instanceof HttpError) {
        error.value = e.field ? '' : e.message
      } else {
        error.value = DEFAULT_REGISTER_ERROR
      }
      throw e
    } finally {
      loading.value = false
    }
  }

  async function logout(): Promise<LogoutResponse | void> {
    loading.value = true
    try {
      const res = await fetch('/api/auth/logout', {
        method: 'POST',
        headers: authStore.authorizationHeader,
      })
      if (res.ok) {
        return await parseResponse<LogoutResponse>(res, '로그아웃 중 문제가 발생했어요.')
      }
    } catch {
      /* Local session should still be cleared when server logout fails. */
    } finally {
      authStore.clearSession()
      loading.value = false
    }
  }

  return {
    loading,
    error,
    login,
    logout,
    registerMember,
    reset,
  }
}
