export interface TemperatureHistory {
  temperatureHistoryId: number
  tradeId: number
  changeValue: number
  reason: string
  createdAt: string
}

export interface ThanksMessage {
  thanksMessageId: number
  tradeId: number
  senderId: number
  senderNickname: string
  content: string
  createdAt: string
}
