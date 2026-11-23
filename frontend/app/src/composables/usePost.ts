import { useApi } from '@/composables/useApi'
import type {
  AuctionSortType,
  CreatePostPayload,
  DonationSortType,
  PageResponse,
  Post,
  PostCreateResponse,
  PostDetail,
  PostFilters,
  TradeType,
  UpdatePostPayload,
} from '@/types/post'

type SortType = DonationSortType | AuctionSortType

export interface FetchPostsParams {
  tradeType: TradeType
  sort: SortType
  page: number
  size?: number
  filters?: Partial<PostFilters>
}

export function usePost() {
  const { loading, error, request } = useApi()

  function fetchPosts(params: FetchPostsParams): Promise<PageResponse<Post>> {
    const q = new URLSearchParams()
    q.set('tradeType', params.tradeType)
    q.set('sort', params.sort)
    q.set('page', String(params.page))
    q.set('size', String(params.size ?? 10))
    const f = params.filters
    if (f?.keyword) q.set('keyword', f.keyword)
    if (f?.category && f.category !== '전체') q.set('category', f.category)
    if (f?.region && f.region !== '전체') q.set('region', f.region)

    return request(`/api/posts?${q.toString()}`, {
      method: 'GET',
      credentials: 'include',
    }, '목록을 불러오지 못했어요.')
  }

  function addFavorite(postId: number): Promise<void> {
    return request(`/api/posts/${postId}/favorites`, {
      method: 'POST',
    }, '찜에 실패했어요.')
  }

  function removeFavorite(postId: number): Promise<void> {
    return request(`/api/posts/${postId}/favorites`, {
      method: 'DELETE',
    }, '찜 취소에 실패했어요.')
  }

  function fetchPostDetail(postId: number): Promise<PostDetail> {
    return request(`/api/posts/${postId}`, {
      method: 'GET',
      credentials: 'include',
    }, '게시글을 불러오지 못했어요.')
  }

  function createPost(payload: CreatePostPayload, images: File[]): Promise<PostCreateResponse> {
    const form = new FormData()
    form.append('metadata', jsonBlob(payload), 'metadata.json')
    images.forEach((image) => form.append('images', image))
    return request('/api/posts', {
      method: 'POST',
      body: form,
    }, '게시글 등록에 실패했어요.')
  }

  function updatePost(postId: number, payload: UpdatePostPayload, images: File[]): Promise<PostDetail> {
    const form = new FormData()
    form.append('metadata', jsonBlob(payload), 'metadata.json')
    images.forEach((image) => form.append('images', image))
    return request(`/api/posts/${postId}`, {
      method: 'PUT',
      body: form,
    }, '게시글 수정에 실패했어요.')
  }

  function deletePost(postId: number): Promise<void> {
    return request(`/api/posts/${postId}`, {
      method: 'DELETE',
    }, '게시글 삭제에 실패했어요.')
  }

  return {
    loading,
    error,
    fetchPosts,
    addFavorite,
    removeFavorite,
    fetchPostDetail,
    createPost,
    updatePost,
    deletePost,
  }
}

function jsonBlob(value: unknown): Blob {
  return new Blob([JSON.stringify(value)], { type: 'application/json' })
}
