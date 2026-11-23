import type { TradeType } from '@/types/post'

export interface AiSuggestionInput {
  itemName?: string
  usedPeriod?: string
  condition?: string
  defects?: string
  accessories?: string
  purchasePrice?: string
  tradeMethod?: string
  keywords?: string
}

export interface AiPostSuggestion {
  title: string
  description: string
  category: string
  tradeType: TradeType
  suggestedStartPrice: number | null
  suggestedBuyNowPrice: number | null
  tags: string[]
  model: string
  generated: boolean
}
