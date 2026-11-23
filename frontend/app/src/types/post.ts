/**
 * src/types/post.ts
 * 게시글 도메인 공통 타입.
 * MainView, PostCard, usePost, postStore 등이 공유.
 */

export type TradeType = 'DONATION' | 'AUCTION'

export type PostStatus =
  | 'OPEN'
  | 'RESERVED'
  | 'IN_TRADE'
  | 'COMPLETED'
  | 'CANCELED'
  | 'HIDDEN'
  | 'DELETED'

/** 경매 전용 상태 — Auction 테이블의 상태. Post.status와는 분리되어 있다. */
export type AuctionStatus = 'OPEN' | 'RESERVED' | 'IN_TRADE' | 'SOLD' | 'FAILED' | 'CANCELED'

export interface Post {
  postId: number
  title: string
  tradeType: TradeType
  status: PostStatus
  category: string
  region: string
  thumbnailUrl: string | null
  favoriteCount: number
  viewCount: number
  createdAt: string

  /** 나눔 전용 — 현재 신청자 수 */
  applicationCount?: number

  /** 경매 전용 */
  currentPrice?: number
  buyNowPrice?: number | null
  bidCount?: number
  auctionEndAt?: string | null
  /** 경매 상태(Auction 테이블) — 카드 상태 표시는 Post.status를 우선 사용 */
  auctionStatus?: AuctionStatus
}

export interface PostAuthor {
  memberId: number
  nickname: string
  profileImageUrl?: string | null
  status: string
}

export interface PostImage {
  imageId: number
  imageUrl: string
  originalFileName: string
  sortOrder: number
}

export interface PostAuction {
  auctionId: number
  startPrice: number
  currentPrice: number
  buyNowPrice?: number | null
  bidUnit: number
  endAt: string
  status: AuctionStatus
  bidCount: number
  bidderCount: number
}

export interface PostDetail extends Post {
  memberId: number
  content: string
  updatedAt: string
  author: PostAuthor
  images: PostImage[]
  auction?: PostAuction | null
  tradeId?: number | null
  chatRoomId?: number | null
}

export interface CreatePostPayload {
  title: string
  content: string
  tradeType: TradeType
  category: string
  location?: string
  startPrice?: number
  buyNowPrice?: number | null
  endAt?: string
}

export interface UpdatePostPayload {
  title: string
  content: string
  category: string
  location?: string
  keepImageIds: number[]
}

export interface PostCreateResponse {
  postId: number
  title: string
  tradeType: TradeType
  status: PostStatus
  thumbnailUrl?: string | null
  createdAt: string
}

export type DonationSortType = 'LATEST' | 'VIEW_COUNT' | 'FAVORITE'
export type AuctionSortType = 'LATEST' | 'END_TIME' | 'VIEW_COUNT' | 'FAVORITE'

export interface PostFilters {
  keyword: string
  /** TradeType 또는 '' (전체) */
  tradeType: TradeType | ''
  /** '전체' 또는 '' 면 비활성 */
  category: string
  region: string
}

/** 페이지 응답 — Spring Data Page 와 동일한 모양 */
export interface PageResponse<T> {
  content: T[]
  totalElements: number
  totalPages: number
  page: number
  size: number
  hasNext: boolean
  number: number
  last: boolean
}

/** UI 표시용 상태 라벨 */
export const POST_STATUS_LABEL: Record<PostStatus, string> = {
  OPEN: '거래가능',
  RESERVED: '예약중',
  IN_TRADE: '거래중',
  COMPLETED: '거래완료',
  CANCELED: '취소됨',
  HIDDEN: '숨김',
  DELETED: '삭제됨',
}

export const TRADE_TYPE_LABEL: Record<TradeType, string> = {
  DONATION: '나눔',
  AUCTION: '경매',
}

export const DONATION_SORT_LABEL: Record<DonationSortType, string> = {
  LATEST: '최신순',
  VIEW_COUNT: '조회 많은',
  FAVORITE: '찜 많은',
}

export const AUCTION_SORT_LABEL: Record<AuctionSortType, string> = {
  LATEST: '최신순',
  END_TIME: '마감 임박',
  VIEW_COUNT: '조회 많은',
  FAVORITE: '찜 많은',
}
