import { defineStore } from 'pinia'
import type { AiPostSuggestion, AiSuggestionInput } from '@/types/aiSuggestion'

export type AiDraftTradeType = 'auction' | 'donation'

export interface EditableAiDraft {
  title: string
  description: string
  category: string
  tradeType: 'AUCTION' | 'DONATION'
  suggestedStartPrice: number | null
  suggestedBuyNowPrice: number | null
  generated: boolean
}

interface AiDraftState {
  images: File[]
  tradeType: AiDraftTradeType | null
  input: AiSuggestionInput
  result: AiPostSuggestion | null
  draft: EditableAiDraft | null
}

const emptyInput = (): AiSuggestionInput => ({
  itemName: '',
  usedPeriod: '',
  condition: '',
  defects: '',
  accessories: '',
  purchasePrice: '',
  tradeMethod: '',
  keywords: '',
})

export const useAiDraftStore = defineStore('aiDraft', {
  state: (): AiDraftState => ({
    images: [],
    tradeType: null,
    input: emptyInput(),
    result: null,
    draft: null,
  }),
  actions: {
    start(tradeType: AiDraftTradeType, images: File[]) {
      this.tradeType = tradeType
      this.images = [...images]
      this.result = null
      this.draft = null
    },
    saveInput(input: AiSuggestionInput) {
      this.input = { ...emptyInput(), ...input }
    },
    setResult(result: AiPostSuggestion) {
      this.result = result
      this.draft = toEditableDraft(result)
    },
    setDraft(draft: EditableAiDraft) {
      this.draft = { ...draft }
    },
    clearResult() {
      this.result = null
      this.draft = null
    },
    clear() {
      this.images = []
      this.tradeType = null
      this.input = emptyInput()
      this.result = null
      this.draft = null
    },
  },
})

function toEditableDraft(result: AiPostSuggestion): EditableAiDraft {
  return {
    title: result.title,
    description: result.description,
    category: result.category,
    tradeType: result.tradeType,
    suggestedStartPrice: result.suggestedStartPrice,
    suggestedBuyNowPrice: result.suggestedBuyNowPrice,
    generated: result.generated,
  }
}
