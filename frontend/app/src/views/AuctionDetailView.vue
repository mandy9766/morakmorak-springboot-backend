<!--
  src/views/AuctionDetailView.vue
  경매 상세 — 현재가/마감/입찰 단위 + 입찰(BidModal)·즉시구매 진입 + 최근 입찰 내역.
  게시글 본문은 PostDetailView가 담당하고, 이 화면은 경매 액션에 집중한다.
-->
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useAuthStore } from '@/stores/auth'
import { usePost } from '@/composables/usePost'
import { createAuctionSocket, useAuction } from '@/composables/useAuction'
import type { PostDetail } from '@/types/post'
import type { BidConfirmResult, BidHistoryItem } from '@/types/auction'
import { BID_STATUS_LABEL } from '@/types/auction'
import PriceDisplay from '@/components/post/PriceDisplay.vue'
import StatusBadge from '@/components/post/StatusBadge.vue'
import BidModal from '@/components/auction/BidModal.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const { fetchPostDetail } = usePost()
const { fetchBidHistory } = useAuction()

const post = ref<PostDetail | null>(null)
const recentBids = ref<BidHistoryItem[]>([])
const loading = ref(true)
const error = ref('')
const showBidModal = ref(false)
const toast = ref('')
const now = ref(Date.now())
let timer: number | undefined
let auctionSocket: ReturnType<typeof createAuctionSocket> | null = null

const postId = computed(() => Number(route.params.postId))
const auction = computed(() => post.value?.auction ?? null)
const isOwner = computed(() => !!authStore.user && post.value?.memberId === authStore.user.memberId)
const isOpen = computed(() =>
  auction.value?.status === 'OPEN' && new Date(auction.value.endAt).getTime() > now.value,
)
const isMyWinning = computed(() =>
  !!authStore.user &&
  recentBids.value.length > 0 &&
  recentBids.value[0].status === 'WINNING' &&
  recentBids.value[0].bidderId === authStore.user.memberId,
)
const remaining = computed(() => {
  if (!auction.value) return ''
  const diff = new Date(auction.value.endAt).getTime() - now.value
  if (diff <= 0) return '마감'
  const h = Math.floor(diff / 3_600_000)
  const m = Math.floor((diff % 3_600_000) / 60_000)
  const s = Math.floor((diff % 60_000) / 1000)
  if (h >= 24) return `${Math.floor(h / 24)}일 ${h % 24}시간 남음`
  return `${h}시간 ${m}분 ${s}초 남음`
})

async function load() {
	loading.value = true
	error.value = ''
  try {
    post.value = await fetchPostDetail(postId.value)
    if (post.value.auction) {
      const page = await fetchBidHistory(post.value.auction.auctionId, 0, 3)
      recentBids.value = page.content
    }
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '경매 정보를 불러오지 못했어요.'
  } finally {
		loading.value = false
	}
}

async function reloadRecentBids() {
	if (!auction.value) return
	const page = await fetchBidHistory(auction.value.auctionId, 0, 3)
	recentBids.value = page.content
}

function connectAuctionSocket() {
	if (!auction.value || auctionSocket) return
	auctionSocket = createAuctionSocket(
		auction.value.auctionId,
		authStore.accessToken,
		async (message) => {
			if (!post.value?.auction || message.auctionId !== post.value.auction.auctionId) return
			post.value.auction.currentPrice = message.currentPrice
			post.value.auction.bidderCount = message.bidderCount
			if (message.eventType === 'BID_PLACED') {
				post.value.auction.bidCount += 1
			}
			await reloadRecentBids()
		},
	)
}

function requireLogin(): boolean {
  if (authStore.isAuthenticated) return true
  router.push({ name: 'login', query: { redirect: route.fullPath } })
  return false
}

function openBidModal() {
  if (!requireLogin()) return
  showBidModal.value = true
}

function goBuyNow() {
  if (!requireLogin() || !post.value) return
  router.push({ name: 'auction-buy-now', params: { postId: post.value.postId } })
}

function goHistory() {
  if (!post.value) return
  router.push({ name: 'auction-bids', params: { postId: post.value.postId } })
}

async function onBidConfirmed(result: BidConfirmResult) {
  showBidModal.value = false
  toast.value = `${result.currentPrice.toLocaleString('ko-KR')}원으로 입찰했어요.`
  await load()
}

function formatDate(value?: string) {
  if (!value) return ''
  return new Date(value).toLocaleString('ko-KR', {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

onMounted(() => {
	load().then(connectAuctionSocket)
	timer = window.setInterval(() => {
		now.value = Date.now()
	}, 1000)
})

onBeforeUnmount(() => {
	if (timer) window.clearInterval(timer)
	auctionSocket?.close()
	auctionSocket = null
})
</script>

<template>
  <main class="shell shell--action">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">경매</div>
      <div class="iconbtn__group" />
    </header>

    <div v-if="loading" class="state">불러오는 중</div>
    <div v-else-if="error" class="state state--error">
      {{ error }}<br />
      <button type="button" @click="load">다시 시도</button>
    </div>

    <template v-else-if="post && auction">
      <section class="head">
        <StatusBadge :status="post.status" />
        <h1 class="head__title">{{ post.title }}</h1>
        <button type="button" class="head__link" @click="router.push({ name: 'post-detail', params: { postId: post.postId } })">
          게시글 보기 ›
        </button>
      </section>

      <section class="panel">
        <div class="panel__countdown" :class="{ 'panel__countdown--closed': !isOpen }">{{ remaining }}</div>
        <div class="panel__grid">
          <PriceDisplay label="현재가" :value="auction.currentPrice" accent />
          <PriceDisplay label="즉시구매가" :value="auction.buyNowPrice" />
        </div>
        <div class="panel__meta">
          <span>입찰 단위 +{{ auction.bidUnit.toLocaleString('ko-KR') }}원</span>
          <span>입찰 {{ auction.bidCount }}건</span>
          <span>입찰자 {{ auction.bidderCount }}명</span>
          <span>마감 {{ formatDate(auction.endAt) }}</span>
        </div>
      </section>

      <section class="bids">
        <div class="bids__head">
          <h2>입찰 현황</h2>
          <button type="button" class="bids__more" @click="goHistory">전체 보기 ›</button>
        </div>
        <p v-if="recentBids.length === 0" class="bids__empty">아직 입찰이 없어요. 첫 입찰자가 되어보세요.</p>
        <ul v-else class="bids__list">
          <li v-for="bid in recentBids" :key="bid.bidId" class="bids__item">
            <span class="bids__price">{{ bid.bidPrice.toLocaleString('ko-KR') }}원</span>
            <span class="bids__status" :class="`bids__status--${bid.status.toLowerCase()}`">
              {{ BID_STATUS_LABEL[bid.status] }}
            </span>
            <span class="bids__time">{{ formatDate(bid.createdAt) }}</span>
          </li>
        </ul>
      </section>

      <p v-if="toast" class="toast">{{ toast }}</p>

      <div class="action-bar">
        <template v-if="isOwner">
          <p class="action-bar__owner">내가 등록한 경매입니다.</p>
        </template>
        <template v-else>
          <button
            type="button"
            class="action-bar__btn action-bar__btn--secondary"
            :disabled="!isOpen || !auction.buyNowPrice"
            @click="goBuyNow"
          >
            {{ auction.buyNowPrice ? `즉시구매 ${auction.buyNowPrice.toLocaleString('ko-KR')}원` : '즉시구매 불가' }}
          </button>
          <button
            type="button"
            class="action-bar__btn action-bar__btn--primary"
            :disabled="!isOpen || isMyWinning"
            @click="openBidModal"
          >
            {{ !isOpen ? '마감된 경매' : isMyWinning ? '현재 최고가' : '입찰하기' }}
          </button>
        </template>
      </div>

      <BidModal
        v-if="showBidModal"
        :auction="auction"
        @close="showBidModal = false"
        @confirmed="onBidConfirmed"
      />
    </template>

    <div v-else class="state">경매 정보가 없는 게시글이에요.</div>
  </main>
</template>

<style scoped>
.state {
  padding: 80px 20px;
  text-align: center;
  color: var(--color-mute, #8a8178);
}

.state--error button {
  margin-top: 10px;
}

.head {
  padding: 16px 20px 4px;
}

.head__title {
  margin: 8px 0 4px;
  font-size: 19px;
}

.head__link {
  border: 0;
  background: none;
  color: var(--color-mute, #8a8178);
  font-size: 13px;
  padding: 0;
  cursor: pointer;
}

.panel {
  margin: 12px 20px;
  border: 1px solid var(--color-line, #e8e0d6);
  border-radius: 16px;
  padding: 16px;
  background: var(--color-surface, #fff);
}

.panel__countdown {
  font-weight: 700;
  color: var(--color-primary, #c98a4b);
  margin-bottom: 10px;
}

.panel__countdown--closed {
  color: var(--color-mute, #8a8178);
}

.panel__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.panel__meta {
  display: flex;
  gap: 12px;
  margin-top: 12px;
  font-size: 12px;
  color: var(--color-mute, #8a8178);
}

.bids {
  margin: 4px 20px 90px;
}

.bids__head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.bids__head h2 {
  font-size: 15px;
  margin: 12px 0;
}

.bids__more {
  border: 0;
  background: none;
  color: var(--color-mute, #8a8178);
  font-size: 13px;
  cursor: pointer;
}

.bids__empty {
  color: var(--color-mute, #8a8178);
  font-size: 13px;
}

.bids__list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.bids__item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 0;
  border-bottom: 1px solid var(--color-line, #e8e0d6);
  font-size: 14px;
}

.bids__price {
  font-weight: 700;
  min-width: 0;
  overflow-wrap: anywhere;
  word-break: break-word;
}

.bids__status {
  font-size: 12px;
  border-radius: 999px;
  padding: 2px 8px;
  background: var(--color-bg, #faf6f1);
  color: var(--color-mute, #8a8178);
}

.bids__status--winning,
.bids__status--won {
  background: var(--color-primary, #c98a4b);
  color: #fff;
}

.bids__time {
  margin-left: auto;
  color: var(--color-mute, #8a8178);
  font-size: 12px;
}

.toast {
  margin: 0 20px 80px;
  padding: 10px 14px;
  background: var(--color-bg, #faf6f1);
  border-radius: 12px;
  font-size: 13px;
}

.action-bar {
  position: fixed;
  bottom: var(--bottom-tab-bar-height, 0px);
  left: 50%;
  transform: translateX(-50%);
  width: min(480px, 100%);
  box-sizing: border-box;
  display: flex;
  gap: 10px;
  padding: 12px 20px calc(12px + env(safe-area-inset-bottom));
  background: var(--color-surface, #fff);
  border-top: 1px solid var(--color-line, #e8e0d6);
}

.action-bar__owner {
  margin: 0 auto;
  color: var(--color-mute, #8a8178);
  font-size: 14px;
  padding: 12px 0;
}

.action-bar__btn {
  flex: 1;
  border: 1px solid var(--color-line, #e8e0d6);
  border-radius: 12px;
  padding: 14px 0;
  font-size: 15px;
  font-weight: 700;
  cursor: pointer;
  background: var(--color-surface, #fff);
}

.action-bar__btn--primary {
  background: var(--color-primary, #c98a4b);
  border-color: var(--color-primary, #c98a4b);
  color: #fff;
}

.action-bar__btn:disabled {
  opacity: 0.5;
  cursor: default;
}
</style>
