import { router } from '@/router'
import { useAuthStore } from '@/stores/auth'
import { HttpError, type AuthResponse } from '@/types/auth'

let refreshPromise: Promise<boolean> | null = null

function headersToRecord(headers?: HeadersInit): Record<string, string> {
  if (!headers) return {}
  if (headers instanceof Headers) return Object.fromEntries(headers.entries())
  if (Array.isArray(headers)) return Object.fromEntries(headers)
  return { ...(headers as Record<string, string>) }
}

async function parseOrThrow<T>(res: Response, fallback: string): Promise<T> {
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

async function doRefresh(): Promise<boolean> {
  const auth = useAuthStore()
  if (!auth.refreshToken) {
    auth.clearSession()
    return false
  }

  try {
    const res = await fetch('/api/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: auth.refreshToken }),
    })
    if (!res.ok) {
      auth.clearSession()
      return false
    }
    const data = (await res.json()) as AuthResponse
    auth.setSession(data.accessToken, data.refreshToken, data.user)
    return true
  } catch {
    auth.clearSession()
    return false
  }
}

export function refreshOnce(): Promise<boolean> {
  if (!refreshPromise) {
    refreshPromise = doRefresh().finally(() => {
      refreshPromise = null
    })
  }
  return refreshPromise
}

function redirectToLogin() {
  const current = router.currentRoute.value
  if (current.name === 'login') return
  router.push({ name: 'login', query: { redirect: current.fullPath } })
}

export async function apiFetch<T>(
  input: string,
  init: Omit<RequestInit, 'headers'> & { headers?: HeadersInit } = {},
  fallback = '요청을 처리하지 못했어요.',
): Promise<T> {
  const auth = useAuthStore()
  const isAuthEndpoint = input.startsWith('/api/auth/')

  const exec = () => fetch(input, {
    ...init,
    headers: {
      ...headersToRecord(init.headers),
      ...auth.authorizationHeader,
    },
  })

  let res = await exec()
  if (res.status === 401 && !isAuthEndpoint) {
    if (auth.refreshToken && await refreshOnce()) {
      res = await exec()
    } else {
      auth.clearSession()
      redirectToLogin()
    }
  }

  return parseOrThrow<T>(res, fallback)
}
