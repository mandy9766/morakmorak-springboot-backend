import { useApi } from '@/composables/useApi'
import type { PageResponse, Post, TradeType } from '@/types/post'

export interface FetchFavoritesParams {
  page: number
  size?: number
  tradeType?: TradeType | ''
}

export function useFavorites() {
  const { loading, error, request } = useApi()

  function fetchFavorites(params: FetchFavoritesParams): Promise<PageResponse<Post>> {
    const q = new URLSearchParams()
    q.set('page', String(params.page))
    q.set('size', String(params.size ?? 10))
    if (params.tradeType) q.set('tradeType', params.tradeType)
    return request(`/api/members/me/favorites?${q.toString()}`, {
      method: 'GET',
    }, '찜 목록을 불러오지 못했어요.')
  }

  return { loading, error, fetchFavorites }
}
