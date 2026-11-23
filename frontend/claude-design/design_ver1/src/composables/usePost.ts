/**
 * src/composables/usePost.ts
 * 게시글 목록 조회 + 찜 토글 API 호출을 캡슐화.
 * 호출자(MainView, postStore)가 loading/error를 직접 받아 처리하기 좋게 ref로 노출.
 */
import { ref } from 'vue'
import { HttpError } from '@/types/auth'
import type {
  Post,
  PageResponse,
  TradeType,
  DonationSortType,
  AuctionSortType,
  PostFilters,
} from '@/types/post'

type SortType = DonationSortType | AuctionSortType

export interface FetchPostsParams {
  tradeType: TradeType
  sort: SortType
  page: number
  size?: number
  filters?: Partial<PostFilters>
}

async function parseOrThrow<T>(res: Response): Promise<T> {
  if (res.ok) return (await res.json()) as T
  let code = 'UNKNOWN_ERROR'
  let message = '요청을 처리하지 못했어요.'
  try {
    const data = await res.json()
    if (typeof data?.code === 'string') code = data.code
    if (typeof data?.message === 'string') message = data.message
  } catch {
    /* ignore */
  }
  throw new HttpError(res.status, code, message)
}

export function usePost() {
  const loading = ref(false)
  const error = ref<string>('')

  /** GET /api/posts — 나눔/경매 목록 조회 */
  async function fetchPosts(params: FetchPostsParams): Promise<PageResponse<Post>> {
    loading.value = true
    error.value = ''
    try {
      const q = new URLSearchParams()
      q.set('tradeType', params.tradeType)
      q.set('sort', params.sort)
      q.set('page', String(params.page))
      q.set('size', String(params.size ?? 10))
      const f = params.filters
      if (f?.keyword) q.set('keyword', f.keyword)
      if (f?.category && f.category !== '전체') q.set('category', f.category)
      if (f?.region && f.region !== '전체') q.set('region', f.region)

      const res = await fetch(`/api/posts?${q.toString()}`, {
        method: 'GET',
        credentials: 'include',
      })
      return await parseOrThrow<PageResponse<Post>>(res)
    } catch (e) {
      error.value = e instanceof HttpError ? e.message : '목록을 불러오지 못했어요.'
      throw e
    } finally {
      loading.value = false
    }
  }

  /** POST /api/posts/{postId}/favorites — 찜 추가 */
  async function addFavorite(postId: number): Promise<void> {
    const res = await fetch(`/api/posts/${postId}/favorites`, {
      method: 'POST',
      credentials: 'include',
    })
    if (!res.ok) throw new HttpError(res.status, 'FAVORITE_FAILED', '찜에 실패했어요.')
  }

  /** DELETE /api/posts/{postId}/favorites — 찜 취소 */
  async function removeFavorite(postId: number): Promise<void> {
    const res = await fetch(`/api/posts/${postId}/favorites`, {
      method: 'DELETE',
      credentials: 'include',
    })
    if (!res.ok) throw new HttpError(res.status, 'UNFAVORITE_FAILED', '찜 취소에 실패했어요.')
  }

  return {
    loading,
    error,
    fetchPosts,
    addFavorite,
    removeFavorite,
  }
}
