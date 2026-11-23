/**
 * src/types/auth.ts
 * 인증 관련 공통 타입. LoginView, SignupView, useAuth, stores/auth 등이 공유합니다.
 */

/** 회원 상태 — 서버 enum과 일치 */
export type MemberStatus = 'ACTIVE' | 'SUSPENDED' | 'WITHDRAWN'

/** 권한 — 서버 enum과 일치 */
export type MemberRole = 'USER' | 'ADMIN'

/** 로그인된 사용자 정보 */
export interface User {
  memberId: number
  email: string
  nickname: string
  profileImageUrl?: string | null
  /** 매너 온도 */
  temperature?: number
  status: MemberStatus
  role: MemberRole
}

/** POST /api/auth/login 요청 */
export interface LoginPayload {
  email: string
  password: string
}

/** POST /api/auth/login 응답 */
export interface AuthResponse {
  accessToken: string
  refreshToken: string
  user: User
}

/** POST /api/auth/signup (회원가입) 요청 */
export interface RegisterPayload {
  email: string
  password: string
  nickname: string
}

/** POST /api/auth/signup 응답 — 가입은 토큰을 주지 않고, 가입된 회원 정보만 돌려준다 */
export interface RegisterResponse {
  memberId: number
  email: string
  nickname: string
  profileImageUrl?: string | null
  temperature?: number
  status: MemberStatus
  role: MemberRole
}

/** POST /api/auth/logout 응답 */
export interface LogoutResponse {
  message: string
}

/** POST /api/auth/refresh 요청 */
export interface RefreshPayload {
  refreshToken: string
}

/** 서버가 내려주는 표준 에러 포맷 */
export interface ApiError {
  /** SCREAMING_SNAKE_CASE 에러 코드 */
  code: string
  /** 사용자 표시용 메시지 */
  message: string
  /** 특정 입력 필드와 연관된 에러인 경우 (예: 'email', 'nickname') */
  field?: keyof RegisterPayload | string
}

/** 알려진 에러 코드 — PROJECT_CONTEXT.md §6 표와 동기화 */
export const AUTH_ERROR_CODES = {
  INVALID_CREDENTIALS: 'INVALID_CREDENTIALS',
  UNAUTHORIZED: 'UNAUTHORIZED',
  MEMBER_NOT_ACTIVE: 'MEMBER_NOT_ACTIVE',
  EMAIL_DUPLICATED: 'EMAIL_DUPLICATED',
  NICKNAME_DUPLICATED: 'NICKNAME_DUPLICATED',
  VALIDATION_FAILED: 'VALIDATION_FAILED',
} as const

export type AuthErrorCode = typeof AUTH_ERROR_CODES[keyof typeof AUTH_ERROR_CODES]

/** ApiError를 던지는 헬퍼 — fetch 응답에서 변환할 때 사용 */
export class HttpError extends Error implements ApiError {
  code: string
  status: number
  field?: string
  constructor(status: number, code: string, message: string, field?: string) {
    super(message)
    this.name = 'HttpError'
    this.status = status
    this.code = code
    this.field = field
  }
}
