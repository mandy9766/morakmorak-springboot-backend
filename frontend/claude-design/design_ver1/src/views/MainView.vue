<!--
  views/MainView.vue
  메인 / 홈 화면 (S01).
  - 헤더 + 검색바 + 거래방식/카테고리/지역 필터 + 나눔 섹션 + 경매 섹션 + 하단탭바
  - 나눔/경매 섹션 독립적 정렬/페이징 (postStore가 두 섹션을 따로 관리)
  - URL 쿼리(?keyword=, ?tradeType=, ?category=, ?region=) 동기화
  - 로그인 필요한 액션(찜)은 비로그인 시 로그인 시트 노출
-->
<script setup lang="ts">
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { usePostStore } from '@/stores/postStore'
import type {
  Post, TradeType,
  DonationSortType, AuctionSortType,
} from '@/types/post'

import AppHeader from '@/components/layout/Header.vue'
import BottomTabBar from '@/components/layout/BottomTabBar.vue'
import SearchBar from '@/components/filter/SearchBar.vue'
import FilterBar from '@/components/filter/FilterBar.vue'
import PostCard from '@/components/post/PostCard.vue'
import PostCardSkeleton from '@/components/post/PostCardSkeleton.vue'
import SortTab from '@/components/post/SortTab.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const postStore = usePostStore()

const isLoggedIn = computed(() => authStore.isAuthenticated)

/* ---------- 상수 ---------- */
const CATEGORIES = [
  '전체', '의류', '가전·디지털', '도서·음반', '가구·생활', '유아·아동', '스포츠·취미', '기타',
]
const REGIONS = [
  '전체', '강남구', '서초구', '송파구', '마포구', '용산구', '종로구', '성북구', '동작구',
]

const DONATION_SORT_OPTIONS: { id: DonationSortType; label: string }[] = [
  { id: 'LATEST', label: '최신순' },
  { id: 'VIEW_COUNT', label: '조회 많은' },
  { id: 'FAVORITE', label: '찜 많은' },
]
const AUCTION_SORT_OPTIONS: { id: AuctionSortType; label: string }[] = [
  { id: 'LATEST', label: '최신순' },
  { id: 'END_TIME', label: '마감 임박' },
  { id: 'VIEW_COUNT', label: '조회 많은' },
  { id: 'FAVORITE', label: '찜 많은' },
]

/* ---------- 로컬 검색 인풋 (debounce/submit 처리용) ---------- */
const keywordInput = ref<string>((route.query.keyword as string) ?? '')

/* ---------- URL 쿼리 → 스토어 초기화 ---------- */
onMounted(async () => {
  postStore.filters.keyword = (route.query.keyword as string) ?? ''
  postStore.filters.tradeType = ((route.query.tradeType as string) ?? '') as TradeType | ''
  postStore.filters.category = (route.query.category as string) ?? '전체'
  postStore.filters.region = (route.query.region as string) ?? '전체'
  keywordInput.value = postStore.filters.keyword
  await postStore.refreshBoth()
})

/* ---------- 스토어 변경 → URL 동기화 ---------- */
function syncQuery() {
  const q: Record<string, string> = {}
  if (postStore.filters.keyword) q.keyword = postStore.filters.keyword
  if (postStore.filters.tradeType) q.tradeType = postStore.filters.tradeType
  if (postStore.filters.category && postStore.filters.category !== '전체')
    q.category = postStore.filters.category
  if (postStore.filters.region && postStore.filters.region !== '전체')
    q.region = postStore.filters.region
  router.replace({ name: 'posts', query: q })
}

watch(
  () => [postStore.filters.tradeType, postStore.filters.category, postStore.filters.region],
  () => { syncQuery(); postStore.refreshBoth() },
)

/* ---------- 검색 submit ---------- */
function onSearchSubmit() {
  postStore.filters.keyword = keywordInput.value.trim()
  syncQuery()
  postStore.refreshBoth()
}

/* ---------- 로그인 시트 ---------- */
type LoginWallAction = 'favorite' | 'write' | 'chat' | 'profile'
const loginWall = ref<LoginWallAction | null>(null)
const LOGIN_WALL_TEXT: Record<LoginWallAction, { title: string; sub: string }> = {
  favorite: { title: '찜하려면 로그인이 필요해요', sub: '마음에 드는 물건을 저장하고 알림으로 받아보세요.' },
  write:    { title: '글을 쓰려면 로그인이 필요해요', sub: '나눔글이나 경매글을 등록할 수 있어요.' },
  chat:     { title: '채팅을 보려면 로그인이 필요해요', sub: '거래 상대와 실시간으로 대화해 보세요.' },
  profile:  { title: '마이페이지는 로그인 후 이용할 수 있어요', sub: '내 거래 내역과 매너 온도를 한눈에 확인할 수 있어요.' },
}

/* ---------- 찜 ---------- */
async function onToggleFavorite(post: Post) {
  if (!isLoggedIn.value) {
    loginWall.value = 'favorite'
    return
  }
  try {
    await postStore.toggleFavorite(post.postId)
  } catch (e) {
    // TODO: toast 시스템 연동
    console.warn(e)
  }
}

function goLoginFromWall() {
  router.push({ name: 'login', query: { redirect: 'posts' } })
}

/* ---------- 정렬 ---------- */
function onDonationSort(v: DonationSortType) { postStore.setDonationSort(v) }
function onAuctionSort(v: AuctionSortType) { postStore.setAuctionSort(v) }

/* ---------- 더보기 ---------- */
function loadMoreDonation() { postStore.loadMore('DONATION') }
function loadMoreAuction()  { postStore.loadMore('AUCTION')  }
</script>

<template>
  <div class="shell">
    <AppHeader :brand="'나눔터'" />

    <div class="search-bar">
      <SearchBar
        v-model="keywordInput"
        @submit="onSearchSubmit"
      />
      <FilterBar
        :trade-type="postStore.filters.tradeType"
        :category="postStore.filters.category"
        :region="postStore.filters.region"
        :categories="CATEGORIES"
        :regions="REGIONS"
        @update:trade-type="postStore.filters.tradeType = $event"
        @update:category="postStore.filters.category = $event"
        @update:region="postStore.filters.region = $event"
      />
    </div>

    <!-- 나눔 섹션 -->
    <section v-if="postStore.showDonation" class="section">
      <div class="section-head">
        <h2 class="section-title">
          나눔
          <span class="section-title__count">{{ postStore.donation.posts.length }}건</span>
        </h2>
      </div>
      <SortTab
        :model-value="postStore.donation.sort"
        :options="DONATION_SORT_OPTIONS"
        @update:model-value="onDonationSort"
      />
      <template v-if="postStore.donation.status === 'loading' && postStore.donation.posts.length === 0">
        <PostCardSkeleton v-for="i in 3" :key="i" />
      </template>
      <template v-else-if="postStore.donation.status === 'error'">
        <div class="errorbox">
          불러오기에 실패했어요.<br />
          <button type="button" @click="postStore.loadSection('DONATION')">다시 시도</button>
        </div>
      </template>
      <template v-else-if="postStore.donation.posts.length === 0">
        <div class="empty">조건에 맞는 나눔글이 없어요.</div>
      </template>
      <template v-else>
        <div class="post-list">
          <PostCard
            v-for="post in postStore.donation.posts"
            :key="post.postId"
            :post="post"
            :is-favorite="postStore.isFavorite(post.postId)"
            @toggle-favorite="onToggleFavorite"
          />
        </div>
        <button
          v-if="!postStore.donation.isLast"
          type="button"
          class="load-more"
          :disabled="postStore.donation.status === 'loading'"
          @click="loadMoreDonation"
        >
          <span v-if="postStore.donation.status === 'loading'" class="load-more-spinner" />
          나눔 더보기
        </button>
      </template>
    </section>

    <!-- 경매 섹션 -->
    <section v-if="postStore.showAuction" class="section">
      <div class="section-head">
        <h2 class="section-title">
          경매
          <span class="section-title__count">{{ postStore.auction.posts.length }}건</span>
        </h2>
      </div>
      <SortTab
        :model-value="postStore.auction.sort"
        :options="AUCTION_SORT_OPTIONS"
        @update:model-value="onAuctionSort"
      />
      <template v-if="postStore.auction.status === 'loading' && postStore.auction.posts.length === 0">
        <PostCardSkeleton v-for="i in 3" :key="i" />
      </template>
      <template v-else-if="postStore.auction.status === 'error'">
        <div class="errorbox">
          불러오기에 실패했어요.<br />
          <button type="button" @click="postStore.loadSection('AUCTION')">다시 시도</button>
        </div>
      </template>
      <template v-else-if="postStore.auction.posts.length === 0">
        <div class="empty">조건에 맞는 경매글이 없어요.</div>
      </template>
      <template v-else>
        <div class="post-list">
          <PostCard
            v-for="post in postStore.auction.posts"
            :key="post.postId"
            :post="post"
            :is-favorite="postStore.isFavorite(post.postId)"
            @toggle-favorite="onToggleFavorite"
          />
        </div>
        <button
          v-if="!postStore.auction.isLast"
          type="button"
          class="load-more"
          :disabled="postStore.auction.status === 'loading'"
          @click="loadMoreAuction"
        >
          <span v-if="postStore.auction.status === 'loading'" class="load-more-spinner" />
          경매 더보기
        </button>
      </template>
    </section>

    <BottomTabBar />

    <!-- 로그인 유도 시트 -->
    <div v-if="loginWall" class="loginwall-backdrop" @click="loginWall = null">
      <div class="loginwall" @click.stop>
        <h3>{{ LOGIN_WALL_TEXT[loginWall].title }}</h3>
        <p>{{ LOGIN_WALL_TEXT[loginWall].sub }}</p>
        <div class="loginwall__actions">
          <button class="btn-ghost" @click="loginWall = null">다음에</button>
          <button class="btn-submit" @click="goLoginFromWall">로그인</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
/*
  레이아웃 + 섹션 + load-more + 로그인 시트 스타일.
  컴포넌트별 자기완결성을 위해 scoped 로 복제했어요. 실제 프로젝트에서는
  assets/main.css 같은 공용 스타일시트로 빼는 것을 권장합니다.
*/
.shell {
  max-width: 480px;
  margin: 0 auto;
  background: var(--color-canvas);
  min-height: 100vh;
  position: relative;
  padding-bottom: 80px;
  box-shadow: 0 0 0 1px rgba(26, 18, 11, 0.04);
}

.search-bar {
  padding: 14px 20px 14px;
  display: flex; flex-direction: column; gap: 12px;
  background: var(--color-canvas);
  border-bottom: 1px solid rgba(26, 18, 11, 0.06);
}

.section { padding: 20px 0 8px; }
.section + .section { border-top: 4px solid var(--color-canvas-soft); padding-top: 24px; }
.section-head {
  padding: 0 20px 12px;
  display: flex; align-items: baseline; justify-content: space-between;
}
.section-title {
  font-family: var(--font-display);
  font-weight: 900; font-size: 24px; letter-spacing: -0.02em;
  color: var(--color-ink); margin: 0;
  display: flex; align-items: baseline; gap: 8px;
}
.section-title__count {
  font-family: var(--font-body);
  font-size: 13px; font-weight: 500;
  color: var(--color-mute); letter-spacing: 0;
}

.post-list { display: flex; flex-direction: column; }

.load-more {
  display: block;
  margin: 12px 20px 0;
  height: 44px;
  border: 1px solid #e6dccb;
  background: var(--color-canvas);
  color: var(--color-ink);
  border-radius: 12px;
  font-family: var(--font-body); font-weight: 600; font-size: 14px;
  cursor: pointer; width: calc(100% - 40px);
}
.load-more:hover { background: var(--color-canvas-soft); }
.load-more:disabled { opacity: 0.6; cursor: not-allowed; }
.load-more-spinner {
  display: inline-block; width: 14px; height: 14px;
  border-radius: 50%;
  border: 2px solid rgba(26, 18, 11, 0.25);
  border-top-color: var(--color-ink);
  animation: spin 0.7s linear infinite;
  vertical-align: -2px; margin-right: 6px;
}
@keyframes spin { to { transform: rotate(360deg); } }

.empty, .errorbox {
  padding: 32px 20px; text-align: center;
  color: var(--color-mute); font-size: 14px;
}
.errorbox button {
  margin-top: 10px;
  border: 1px solid var(--color-ink); background: var(--color-canvas);
  color: var(--color-ink); height: 36px; padding: 0 16px;
  border-radius: 9999px; font-weight: 600; font-size: 13px; cursor: pointer;
}

/* 로그인 유도 시트 */
.loginwall-backdrop {
  position: fixed; inset: 0;
  background: rgba(26, 18, 11, 0.4); z-index: 80;
  display: grid; place-items: end center;
  animation: fadeIn 180ms ease-out;
}
.loginwall {
  width: 100%; max-width: 480px;
  background: var(--color-canvas);
  border-radius: 24px 24px 0 0;
  padding: 24px 24px 32px;
  display: flex; flex-direction: column; gap: 12px;
  animation: slideUp 240ms ease-out;
}
.loginwall h3 { font-family: var(--font-body); font-weight: 700; font-size: 18px; margin: 0; color: var(--color-ink); }
.loginwall p  { font-size: 14px; color: var(--color-body); margin: 0; }
.loginwall__actions { display: flex; gap: 10px; margin-top: 8px; }
.btn-submit, .btn-ghost { flex: 1; height: 48px; border-radius: 24px; cursor: pointer; font-size: 15px; font-weight: 600; }
.btn-submit { border: 0; background: var(--color-primary); color: var(--color-on-primary); }
.btn-ghost  { border: 0; background: var(--color-canvas-soft); color: var(--color-ink); }
@keyframes fadeIn { from { opacity: 0; } to { opacity: 1; } }
@keyframes slideUp { from { transform: translateY(40px); opacity: 0; } to { transform: translateY(0); opacity: 1; } }
</style>
