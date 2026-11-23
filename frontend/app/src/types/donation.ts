export interface ShareApplicationResponse {
  applicationId: number
}

export interface ShareApplicant {
  applicationId: number
  memberId: number
  nickname: string
  profileImageUrl?: string | null
  temperature?: number | null
  message?: string | null
  donationGivenCount: number
  appliedAt: string
}
