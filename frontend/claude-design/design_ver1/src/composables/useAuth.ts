/**
 * useAuth.ts
 * 인증 관련 API 호출(login / logout / registerMember)을 캡슐화하는 컴포저블.
 * - 로딩/에러 상태를 ref로 노출
 * - 성공 시 Pinia 스토어(useAuthStore)에 세션 저장 (login 한정)
 * - 실패 시 서버 메시지를 error ref에 채우고, HttpError를 다시 throw
 */
import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'
import {
  HttpError,
  type LoginPayload,
  type AuthResponse,
  type RegisterPayload,
  type RegisterResponse,
} from '@/types/auth'

const DEFAULT_LOGIN_ERROR = '로그인 중 문제가 발생했어요. 잠시 후 다시 시도해 주세요.'
const DEFAULT_REGISTER_ERROR = '회원가입 중 문제가 발생했어요. 잠시 후 다시 시도해 주세요.'

/** fetch 응답을 받아 4xx/5xx면 HttpError로 변환하여 throw, 2xx면 JSON 반환 */
async function parseResponse<T>(res: Response, fallback: string): Promise<T> {
  if (res.ok) {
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
    /* 본문이 JSON이 아닐 수 있음 */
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

  /** POST /api/auth/login — 성공 시 Pinia 스토어에 세션 저장 */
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
      authStore.setSession(data.token, data.user)
      return data
    } catch (e) {
      if (e instanceof HttpError) {
        // 401인데 서버가 메시지를 안 줬으면 기본 카피로 보완
        if (e.status === 401 && e.message === DEFAULT_LOGIN_ERROR) {
          error.value = '이메일 또는 비밀번호가 올바르지 않습니다.'
        } else {
          error.value = e.message
        }
      } else {
        error.value = DEFAULT_LOGIN_ERROR
      }
      throw e
    } finally {
      loading.value = false
    }
  }

  /** POST /api/members — 회원가입. 토큰 발급 없음(가입 후 로그인 화면으로 이동). */
  async function registerMember(payload: RegisterPayload): Promise<RegisterResponse> {
    loading.value = true
    error.value = ''
    try {
      const res = await fetch('/api/members', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify(payload),
      })
      return await parseResponse<RegisterResponse>(res, DEFAULT_REGISTER_ERROR)
    } catch (e) {
      if (e instanceof HttpError) {
        // 필드 단위 에러(이메일/닉네임 중복)는 컴포넌트가 필드 옆에 표시할 수 있도록
        // error.value(폼 공통 에러)는 비워둔다.
        if (e.field) {
          error.value = ''
        } else {
          error.value = e.message
        }
      } else {
        error.value = DEFAULT_REGISTER_ERROR
      }
      throw e
    } finally {
      loading.value = false
    }
  }

  /** POST /api/auth/logout — 실패해도 로컬 세션은 정리 */
  async function logout(): Promise<void> {
    loading.value = true
    try {
      await fetch('/api/auth/logout', { method: 'POST', credentials: 'include' })
    } catch {
      /* 네트워크 실패는 무시 */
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
