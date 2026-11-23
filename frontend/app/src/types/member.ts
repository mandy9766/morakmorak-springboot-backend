import type { MemberRole, MemberStatus } from '@/types/auth'

export interface TradeSummary {
  totalCount: number
  inProgressCount: number
  completedCount: number
  canceledCount: number
}

export interface MyProfile {
  memberId: number
  email: string
  nickname: string
  profileImageUrl: string | null
  temperature: number
  role: MemberRole
  status: MemberStatus
  tradeSummary: TradeSummary
}

export interface UpdateProfilePayload {
  nickname?: string
  profileImage?: File | null
}

export interface UpdateProfileResult {
  memberId: number
  nickname: string
  profileImageUrl: string | null
}
