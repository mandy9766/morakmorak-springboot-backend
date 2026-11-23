import { useApi } from '@/composables/useApi'
import type { AiPostSuggestion, AiSuggestionInput } from '@/types/aiSuggestion'

export function useAiSuggestion() {
  const { loading: isSuggesting, error, request } = useApi()

  function requestSuggestion(images: File[], input: AiSuggestionInput = {}): Promise<AiPostSuggestion> {
    const form = new FormData()
    images.slice(0, 5).forEach((image) => form.append('images', image))
    appendIfPresent(form, 'itemName', input.itemName)
    appendIfPresent(form, 'usedPeriod', input.usedPeriod)
    appendIfPresent(form, 'condition', input.condition)
    appendIfPresent(form, 'defects', input.defects)
    appendIfPresent(form, 'accessories', input.accessories)
    appendIfPresent(form, 'purchasePrice', input.purchasePrice)
    appendIfPresent(form, 'tradeMethod', input.tradeMethod)
    appendIfPresent(form, 'keywords', input.keywords)
    return request('/api/posts/ai-suggestions', {
      method: 'POST',
      body: form,
    }, 'AI 소개글 만들기에 실패했어요.')
  }

  return {
    isSuggesting,
    error,
    requestSuggestion,
  }
}

function appendIfPresent(form: FormData, key: keyof AiSuggestionInput, value: string | undefined) {
  const normalized = value?.trim()
  if (normalized) {
    form.append(key, normalized)
  }
}
