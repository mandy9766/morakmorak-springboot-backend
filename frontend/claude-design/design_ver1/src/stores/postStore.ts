/**
 * src/stores/postStore.ts
 * 메인 화면의 나눔/경매 두 섹션과 필터 상태를 관리하는 Pinia 스토어.
 * - 두 섹션은 독립적인 정렬/페이지/로딩 상태를 가진다 (한쪽 정렬을 바꿔도 다른 쪽은 그대로).
 * - 필터(keyword, category, region)는 두 섹션 공통.
 * - URL 쿼리 동기화는 컴포넌트(MainView)에서 처리하고, 스토어는 데이터에 집중한다.
 */
import { defineStore } from 'pinia'
import { usePost } from '@/composables/usePost'
import type {
  Post,
  TradeType,
  DonationSortType,
  AuctionSortType,
  PostFilters,
} from '@/types/post'

type LoadStatus = 'idle' | 'loading' | 'loaded' | 'error'

interface SectionState<S extends string> {
  posts: Post[]
  sort: S
  page: number
  isLast: boolean
  status: LoadStatus
}

interface State {
  donation: SectionState<DonationSortType>
  auction: SectionState<AuctionSortType>
  filters: PostFilters
  /** 찜한 게시글 id 집합 (서버에서 로그인 직후 fetch). */
  favoriteIds: Set<number>
}

const PAGE_SIZE = 10

export const usePostStore = defineStore('post', {
  state: (): State => ({
    donation: { posts: [], sort: 'LATEST', page: 0, isLast: true, status: 'idle' },
    auction:  { posts: [], sort: 'END_TIME', page: 0, isLast: true, status: 'idle' },
    filters:  { keyword: '', tradeType: '', category: '전체', region: '전체' },
    favoriteIds: new Set(),
  }),

  getters: {
    isLoading: (s) => s.donation.status === 'loading' || s.auction.status === 'loading',
    showDonation: (s) => s.filters.tradeType !== 'AUCTION',
    showAuction:  (s) => s.filters.tradeType !== 'DONATION',
    isFavorite:   (s) => (postId: number) => s.favoriteIds.has(postId),
  },

  actions: {
    /** 필터 한 번에 갱신 + 두 섹션 재조회 */
    async applyFilters(patch: Partial<PostFilters>) {
      this.filters = { ...this.filters, ...patch }
      await this.refreshBoth()
    },

    setDonationSort(sort: DonationSortType) {
      this.donation.sort = sort
      this.donation.page = 0
      this.donation.posts = []
      return this.loadSection('DONATION')
    },

    setAuctionSort(sort: AuctionSortType) {
      this.auction.sort = sort
      this.auction.page = 0
      this.auction.posts = []
      return this.loadSection('AUCTION')
    },

    /** 페이지 진입 시 — 두 섹션 동시 로드 */
    async refreshBoth() {
      this.donation.page = 0
      this.donation.posts = []
      this.auction.page = 0
      this.auction.posts = []
      const tasks: Promise<unknown>[] = []
      if (this.showDonation) tasks.push(this.loadSection('DONATION'))
      if (this.showAuction)  tasks.push(this.loadSection('AUCTION'))
      await Promise.all(tasks)
    },

    /** 한 섹션 로드 (append) */
    async loadSection(tradeType: TradeType) {
      const key = tradeType === 'DONATION' ? 'donation' : 'auction'
      const section = this[key]
      section.status = 'loading'
      const { fetchPosts } = usePost()
      try {
        const res = await fetchPosts({
          tradeType,
          sort: section.sort,
          page: section.page,
          size: PAGE_SIZE,
          filters: this.filters,
        })
        section.posts = section.page === 0 ? res.content : [...section.posts, ...res.content]
        section.isLast = res.last
        section.status = 'loaded'
      } catch {
        section.status = 'error'
      }
    },

    /** "더보기" — page+1 후 append */
    async loadMore(tradeType: TradeType) {
      const key = tradeType === 'DONATION' ? 'donation' : 'auction'
      const section = this[key]
      if (section.isLast || section.status === 'loading') return
      section.page += 1
      await this.loadSection(tradeType)
    },

    /**
     * 찜 토글 (낙관적 업데이트).
     * 로그인 가드는 호출자(컴포넌트)가 처리.
     */
    async toggleFavorite(postId: number) {
      const wasFav = this.favoriteIds.has(postId)
      // optimistic
      if (wasFav) this.favoriteIds.delete(postId)
      else this.favoriteIds.add(postId)
      this.patchPostFavoriteCount(postId, wasFav ? -1 : +1)

      const { addFavorite, removeFavorite } = usePost()
      try {
        if (wasFav) await removeFavorite(postId)
        else await addFavorite(postId)
      } catch {
        // rollback
        if (wasFav) this.favoriteIds.add(postId)
        else this.favoriteIds.delete(postId)
        this.patchPostFavoriteCount(postId, wasFav ? +1 : -1)
        throw new Error('찜 처리에 실패했어요. 잠시 후 다시 시도해 주세요.')
      }
    },

    patchPostFavoriteCount(postId: number, delta: number) {
      for (const section of [this.donation, this.auction]) {
        const p = section.posts.find((x) => x.postId === postId)
        if (p) p.favoriteCount = Math.max(0, p.favoriteCount + delta)
      }
    },

    /** 로그인 직후 서버에서 내 찜 id 목록 받아 캐싱 */
    setFavoriteIds(ids: number[]) {
      this.favoriteIds = new Set(ids)
    },
  },
})
