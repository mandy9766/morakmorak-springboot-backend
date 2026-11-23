export type NotificationType =
  | 'DONATION_SELECTED'
  | 'DONATION_APPLIED'
  | 'BID_PLACED'
  | 'BID_OUTBID'
  | 'AUCTION_WON'
  | 'BUY_NOW_CONFIRMED'
  | 'PAYMENT_COMPLETED'
  | 'SETTLEMENT_COMPLETED'
  | 'TRADE_CANCELED'
  | 'THANKS_MESSAGE_RECEIVED'
  | 'CHAT_NEW_MESSAGE'
  | 'REPORT_PROCESSED'

export interface NotificationItem {
  notificationId: number
  memberId: number
  type: NotificationType
  title: string
  content: string | null
  targetPostId: number | null
  targetTradeId: number | null
  targetChatRoomId: number | null
  targetUrl: string | null
  read: boolean
  readAt: string | null
  createdAt: string
}
