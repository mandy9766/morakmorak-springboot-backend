/**
 * stores/auth.ts
 * Pinia 인증 스토어 — 토큰 / 유저 정보를 localStorage에 미러링.
 */
import { defineStore } from 'pinia'
import type { User } from '@/types/auth'

interface State {
  token: string | null
  user: User | null
}

const TOKEN_KEY = 'auth.token'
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
    token: localStorage.getItem(TOKEN_KEY),
    user: readUser(),
  }),

  getters: {
    isAuthenticated: (s): boolean => !!s.token,
    nickname: (s): string => s.user?.nickname ?? '',
    isAdmin: (s): boolean => s.user?.role === 'ADMIN',
  },

  actions: {
    setSession(token: string, user: User) {
      this.token = token
      this.user = user
      localStorage.setItem(TOKEN_KEY, token)
      localStorage.setItem(USER_KEY, JSON.stringify(user))
    },
    clearSession() {
      this.token = null
      this.user = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    },
  },
})
