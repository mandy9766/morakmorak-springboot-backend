export type ChatTradeType = 'DONATION' | 'AUCTION'
export type ChatTradeStatus = 'CREATED' | 'IN_TRADE' | 'COMPLETED' | 'CANCELED'
export type ChatRoomStatus = 'ACTIVE' | 'COMPLETED' | 'CANCELED' | 'BLOCKED'
export type ChatMessageType = 'TEXT' | 'IMAGE' | 'SYSTEM' | 'LOCATION'
export type ChatMyRole = 'SELLER' | 'BUYER'

export interface ChatLocation {
  name: string
  address?: string | null
  latitude: number
  longitude: number
  provider?: string | null
  placeId?: string | null
}

export interface ChatSendPayload {
  content: string
  messageType?: ChatMessageType
  location?: ChatLocation | null
}

export interface ChatCounterpart {
  memberId: number
  nickname: string
  profileImageUrl?: string | null
  temperature?: number | null
}

export interface ChatRoom {
  chatRoomId: number
  tradeId: number
  postId: number
  postTitle: string
  thumbnailImageUrl?: string | null
  tradeType: ChatTradeType
  tradeStatus: ChatTradeStatus
  roomStatus: ChatRoomStatus
  myRole: ChatMyRole
  counterpart: ChatCounterpart
  finalPrice: number
  lastMessageContent?: string | null
  lastMessageAt?: string | null
  unreadCount: number
}

export interface ChatMessage {
  messageId: number
  chatRoomId: number
  senderId?: number | null
  content: string
  messageType: ChatMessageType
  location?: ChatLocation | null
  mine: boolean
  createdAt: string
}
