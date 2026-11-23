/**
 * stores/auth.ts
 * Pinia 인증 스토어 — 토큰 / 유저 정보를 localStorage에 미러링.
 */
import { defineStore } from 'pinia'
import type { User } from '@/types/auth'

interface State {
  accessToken: string | null
  refreshToken: string | null
  user: User | null
}

const ACCESS_TOKEN_KEY = 'auth.accessToken'
const REFRESH_TOKEN_KEY = 'auth.refreshToken'
const USER_KEY = 'auth.user'

function readUser(): User | null {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? (JSON.parse(raw) as User) : null
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', {
  state: (): State => ({
    accessToken: localStorage.getItem(ACCESS_TOKEN_KEY),
    refreshToken: localStorage.getItem(REFRESH_TOKEN_KEY),
    user: readUser(),
  }),

  getters: {
    isAuthenticated: (s): boolean => !!s.accessToken,
    token: (s): string | null => s.accessToken,
    authorizationHeader: (s): Record<string, string> => (
      s.accessToken ? { Authorization: `Bearer ${s.accessToken}` } : {}
    ),
    nickname: (s): string => s.user?.nickname ?? '',
    isAdmin: (s): boolean => s.user?.role === 'ADMIN',
  },

  actions: {
    setSession(accessToken: string, refreshToken: string, user: User) {
      this.accessToken = accessToken
      this.refreshToken = refreshToken
      this.user = user
      localStorage.setItem(ACCESS_TOKEN_KEY, accessToken)
      localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken)
      localStorage.setItem(USER_KEY, JSON.stringify(user))
    },
    setAccessToken(accessToken: string) {
      this.accessToken = accessToken
      localStorage.setItem(ACCESS_TOKEN_KEY, accessToken)
    },
    patchUser(partial: Partial<User>) {
      if (!this.user) return
      this.user = { ...this.user, ...partial }
      localStorage.setItem(USER_KEY, JSON.stringify(this.user))
    },
    clearSession() {
      this.accessToken = null
      this.refreshToken = null
      this.user = null
      localStorage.removeItem(ACCESS_TOKEN_KEY)
      localStorage.removeItem(REFRESH_TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    },
  },
})
