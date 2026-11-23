/**
 * src/types/auction.ts
 * 경매 입찰/즉시구매 API 응답 타입 — AuctionDetailView, BidModal, useAuction이 공유.
 */
import type { AuctionStatus } from '@/types/post'

export type BidStatus = 'WINNING' | 'OUTBID' | 'WON' | 'LOST' | 'CANCELED'

export interface BidPaymentReady {
  auctionId: number
  bidderId: number
  bidPrice: number
  amount: number
  orderId: string
  orderName: string
  pgProvider: string
}

export interface BidConfirmResult {
  auctionId: number
  bidId: number
  paymentId: number | null
  currentPrice: number
  bidCount: number
  status: AuctionStatus
}

export interface BidHistoryItem {
  bidId: number
  auctionId: number
  bidderId: number
  bidPrice: number
  status: BidStatus
  createdAt: string
}

export interface AuctionBidBroadcast {
  auctionId: number
  postId: number
  currentPrice: number
  eventType: 'BID_PLACED' | 'BUY_NOW_CONFIRMED'
  bidderCount: number
}

export interface BuyNowPaymentReady {
  auctionId: number
  buyerId: number
  amount: number
  orderId: string
  orderName: string
  pgProvider: string
}

export interface BuyNowConfirmResult {
  auctionId: number
  bidId: number
  paymentId: number | null
  tradeId: number
  chatRoomId: number
  currentPrice: number
  bidCount: number
  status: AuctionStatus
}

export const BID_STATUS_LABEL: Record<BidStatus, string> = {
  WINNING: '최고가',
  OUTBID: '밀려남',
  WON: '낙찰',
  LOST: '유찰',
  CANCELED: '취소',
}
