import type { AuctionStatus, Post, PostStatus, TradeType } from '@/types/post'
import type { BidStatus } from '@/types/auction'

export type MyPost = Post

export interface MyBid {
  auctionId: number
  postId: number
  title: string
  thumbnailUrl: string | null
  myBidPrice: number
  bidStatus: BidStatus
  currentPrice: number
  auctionStatus: AuctionStatus
  endAt: string
  bidAt: string
}

export type MyTradeRole = 'SELLER' | 'BUYER'
export type MyTradeStatus = 'IN_TRADE' | 'COMPLETED' | 'CANCELED'

export interface MyTrade {
  tradeId: number
  postId: number
  title: string
  thumbnailUrl: string | null
  tradeType: TradeType
  myRole: MyTradeRole
  counterpartNickname: string
  counterpartRegion?: string | null
  finalPrice: number
  status: MyTradeStatus
  chatRoomId: number | null
  tempDelta?: number | null
  createdAt: string
  completedAt?: string | null
  canceledAt?: string | null
}

export type PaymentRole = 'PAYER' | 'PAYEE'
export type PaymentStatus = 'HELD' | 'SETTLED' | 'REFUNDED'
export type RefundReason = 'OUTBID' | 'TRADE_CANCELED' | 'BID_REJECTED'

export interface MyPayment {
  paymentId: number
  postId: number
  title: string
  thumbnailUrl: string | null
  amount: number
  status: PaymentStatus
  refundReason?: RefundReason | null
  tradeId?: number | null
  createdAt: string
}

export type DonationCandidateStatus = 'WAITING' | 'SELECTED' | 'REJECTED' | 'CANCELED' | 'COMPLETED'

export interface MyDonation {
  applicationId: number
  postId: number
  title: string
  thumbnailUrl: string | null
  providerNickname: string
  candidateStatus: DonationCandidateStatus
  message?: string | null
  appliedAt: string
}

export type MyPostStatusFilter = PostStatus | ''
export type MyPostTypeFilter = 'DONATION' | 'AUCTION' | ''
export type MyBidStatusFilter = BidStatus | ''
export type MyTradeStatusFilter = MyTradeStatus | ''
export type MyPaymentStatusFilter = PaymentStatus | ''
export type MyDonationStatusFilter = DonationCandidateStatus | ''
