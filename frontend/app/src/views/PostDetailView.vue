<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useAuthStore } from '@/stores/auth'
import { usePostStore } from '@/stores/postStore'
import { usePost } from '@/composables/usePost'
import { useDonation } from '@/composables/useDonation'
import type { PostDetail } from '@/types/post'
import PostGallery from '@/components/post/PostGallery.vue'
import StatusBadge from '@/components/post/StatusBadge.vue'
import TradeBadge from '@/components/post/TradeBadge.vue'
import PriceDisplay from '@/components/post/PriceDisplay.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const postStore = usePostStore()
const { fetchPostDetail, deletePost } = usePost()
const donation = useDonation()

const post = ref<PostDetail | null>(null)
const loading = ref(true)
const error = ref('')
const deleting = ref(false)
const canceling = ref(false)
const alreadyApplied = ref(false)

const postId = computed(() => Number(route.params.postId))
const isOwner = computed(() => !!authStore.user && post.value?.memberId === authStore.user.memberId)
const auctionBidded = computed(() => isAuction.value && (post.value?.auction?.bidCount ?? 0) > 0)
const isFavorite = computed(() => post.value ? postStore.isFavorite(post.value.postId) : false)
const isAuction = computed(() => post.value?.tradeType === 'AUCTION')
const isDonation = computed(() => post.value?.tradeType === 'DONATION')
const region = computed(() => post.value?.region || '지역 미입력')
const canBidAuction = computed(() =>
  !!post.value && isAuction.value && post.value.status === 'OPEN' && post.value.auction?.status === 'OPEN',
)
const canBuyNowAuction = computed(() =>
  canBidAuction.value && !!post.value?.auction?.buyNowPrice,
)
const canGoToChat = computed(() =>
  !!post.value &&
  !isOwner.value &&
  !!post.value.chatRoomId &&
  (post.value.status === 'RESERVED' || post.value.status === 'IN_TRADE'),
)
const actionLabel = computed(() => {
  if (!post.value || post.value.status !== 'OPEN') return '거래 불가'
  return isAuction.value ? '입찰하기' : '나눔 신청 준비중'
})
const donationOwnerAction = computed(() => {
  if (!post.value || !isDonation.value) return null
  if (post.value.status === 'OPEN') return { label: '신청자 보기', route: 'donation-applicants' }
  if (post.value.status === 'RESERVED' || post.value.status === 'IN_TRADE') {
    return { label: '나눔 완료', route: 'donation-complete' }
  }
  return null
})
const canApplyDonation = computed(() =>
  !!post.value && isDonation.value && post.value.status === 'OPEN' && !isOwner.value && !alreadyApplied.value,
)
const canCancelDonation = computed(() =>
  isDonation.value && isOwner.value &&
  !!post.value?.tradeId &&
  (post.value.status === 'RESERVED' || post.value.status === 'IN_TRADE'),
)
const donationProgressLabel = computed(() => {
  if (!post.value) return ''
  return ({
    OPEN: '신청 접수 중',
    RESERVED: '거래 진행',
    IN_TRADE: '거래 진행',
    COMPLETED: '거래완료',
    CANCELED: '거래취소',
    HIDDEN: '숨김',
    DELETED: '삭제됨',
  } as Record<string, string>)[post.value.status] ?? '진행 상태 확인'
})

function formatDate(value?: string) {
  if (!value) return ''
  return new Date(value).toLocaleString('ko-KR', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

async function load() {
  loading.value = true
  error.value = ''
  alreadyApplied.value = false
  try {
    post.value = await fetchPostDetail(postId.value)
    if (
      authStore.isAuthenticated &&
      post.value.tradeType === 'DONATION' &&
      post.value.status === 'OPEN' &&
      post.value.memberId !== authStore.user?.memberId
    ) {
      alreadyApplied.value = await donation.checkApplied(postId.value)
    }
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '게시글을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

async function toggleFavorite() {
  if (!post.value) return
  if (!authStore.isAuthenticated) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  const wasFavorite = isFavorite.value
  await postStore.toggleFavorite(post.value.postId)
  post.value.favoriteCount = Math.max(0, post.value.favoriteCount + (wasFavorite ? -1 : 1))
}

async function removePost() {
  if (!post.value || deleting.value) return
  if (!window.confirm('게시글을 삭제할까요?')) return
  deleting.value = true
  try {
    await deletePost(post.value.postId)
    router.replace({ name: 'posts' })
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '게시글을 삭제하지 못했어요.'
  } finally {
    deleting.value = false
  }
}

function goDonationApply() {
  if (!post.value) return
  if (!authStore.isAuthenticated) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  router.push({ name: 'donation-apply', params: { postId: post.value.postId } })
}

function goAuctionDetail() {
  if (!post.value) return
  router.push({ name: 'auction-detail', params: { postId: post.value.postId } })
}

function goBuyNow() {
  if (!post.value) return
  if (!authStore.isAuthenticated) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  router.push({ name: 'auction-buy-now', params: { postId: post.value.postId } })
}

function goDonationOwnerFlow() {
  if (!post.value || !donationOwnerAction.value) return
  router.push({ name: donationOwnerAction.value.route, params: { postId: post.value.postId } })
}

async function cancelDonationPost() {
  if (!post.value?.tradeId || canceling.value) return
  if (!window.confirm('나눔을 취소할까요? 취소 후에는 되돌릴 수 없어요.')) return
  canceling.value = true
  error.value = ''
  try {
    await donation.cancelDonation(post.value.tradeId)
    post.value = await fetchPostDetail(postId.value)
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '나눔 취소에 실패했어요.'
  } finally {
    canceling.value = false
  }
}

onMounted(load)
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
      <div class="topbar__title">{{ post?.title || '게시글' }}</div>
      <div class="iconbtn__group" />
    </header>

    <template v-if="loading">
      <div class="detail-loading">불러오는 중</div>
    </template>

    <template v-else-if="error">
      <div class="errorbox">
        {{ error }}<br />
        <button type="button" @click="load">다시 시도</button>
      </div>
    </template>

    <template v-else-if="post">
      <PostGallery :images="post.images" :status="post.status" :title="post.title" />

      <section class="seller">
        <div class="seller__avatar">{{ post.author.nickname.slice(0, 1) }}</div>
        <div class="seller__info">
          <div class="seller__name">{{ post.author.nickname }}</div>
          <div class="seller__region">{{ region }}</div>
        </div>
      </section>

      <section class="detail-section">
        <div class="detail-badges">
          <TradeBadge :trade-type="post.tradeType" />
          <StatusBadge :status="post.status" />
        </div>
        <h1 class="detail-title">{{ post.title }}</h1>
        <div class="detail-meta">
          <span>{{ post.category }}</span>
          <span class="detail-meta__dot" />
          <span>{{ formatDate(post.createdAt) }}</span>
        </div>
        <p class="detail-description">{{ post.content }}</p>
        <div class="detail-stats">
          <span class="detail-stats__item">찜 {{ post.favoriteCount }}</span>
          <span class="detail-stats__item">조회 {{ post.viewCount }}</span>
        </div>
      </section>

      <section v-if="post.auction" class="auction-card">
        <div class="auction-card__countdown-row">
          <span class="auction-card__countdown">마감 {{ formatDate(post.auction.endAt) }}</span>
          <span class="auction-card__end">입찰 {{ post.auction.bidCount }}건</span>
        </div>
        <div class="auction-card__grid">
          <PriceDisplay label="현재가" :value="post.auction.currentPrice" accent />
          <PriceDisplay label="즉시구매가" :value="post.auction.buyNowPrice" />
        </div>
        <div class="auction-card__actions">
          <span class="auction-card__bidders">입찰자 {{ post.auction.bidderCount ?? 0 }}명</span>
          <button type="button" class="auction-card__link" @click="goAuctionDetail">
            입찰 현황 보기
          </button>
        </div>
      </section>
      <section v-else-if="isDonation" class="donation-strip">
          <div class="donation-strip__text">
            <span class="donation-strip__label">나눔 거래</span>
          <span class="donation-strip__count">{{ donationProgressLabel }}</span>
          </div>
        </section>

      <div v-if="isOwner" class="action-bar action-bar--owner">
        <template v-if="donationOwnerAction?.route === 'donation-complete'">
          <button
            type="button"
            class="action-bar__btn action-bar__btn--cancel"
            :disabled="canceling || !canCancelDonation"
            @click="cancelDonationPost"
          >
            {{ canceling ? '취소 중' : '나눔 취소' }}
          </button>
          <button
            type="button"
            class="action-bar__btn action-bar__btn--primary"
            @click="goDonationOwnerFlow"
          >
            나눔 완료
          </button>
        </template>
        <button
          v-else-if="donationOwnerAction"
          type="button"
          class="action-bar__btn action-bar__btn--primary"
          @click="goDonationOwnerFlow"
        >
          {{ donationOwnerAction.label }}
        </button>
        <template v-else-if="auctionBidded">
          <span class="action-bar__notice">입찰 중인 경매는 수정·삭제할 수 없습니다.</span>
        </template>
        <template v-else>
          <button type="button" class="action-bar__btn action-bar__btn--secondary" @click="router.push({ name: 'post-edit', params: { postId: post.postId } })">수정</button>
          <button type="button" class="action-bar__btn action-bar__btn--ink" :disabled="deleting" @click="removePost">
            {{ deleting ? '삭제 중' : '삭제' }}
          </button>
        </template>
      </div>
      <div v-else class="action-bar">
        <button
          type="button"
          class="action-bar__heart"
          :class="{ 'action-bar__heart--active': isFavorite }"
          :aria-label="isFavorite ? '찜 취소' : '찜하기'"
          @click="toggleFavorite"
        >
          <svg width="21" height="21" viewBox="0 0 24 24" :fill="isFavorite ? 'currentColor' : 'none'" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78L12 21.23l8.84-8.84a5.5 5.5 0 0 0 0-7.78z" />
          </svg>
        </button>
        <div v-if="post.auction && !canBuyNowAuction" class="action-bar__pricecol">
          <span class="action-bar__pricelabel">현재가</span>
          <span class="action-bar__price">{{ post.auction.currentPrice.toLocaleString('ko-KR') }}원</span>
        </div>
        <button
          v-if="canBuyNowAuction"
          type="button"
          class="action-bar__btn action-bar__btn--secondary"
          @click="goBuyNow"
        >
          즉시구매
        </button>
        <button
          v-if="canGoToChat"
          type="button"
          class="action-bar__btn action-bar__btn--primary"
          @click="router.push({ name: 'chat-room', params: { chatRoomId: post!.chatRoomId } })"
        >
          채팅하기
        </button>
        <button
          v-else
          type="button"
          class="action-bar__btn action-bar__btn--primary"
          :disabled="!canApplyDonation && !canBidAuction"
          @click="isAuction ? goAuctionDetail() : canApplyDonation ? goDonationApply() : undefined"
        >
          {{ canBidAuction ? '입찰하기' : canApplyDonation ? '나눔 신청' : alreadyApplied ? '신청 완료' : actionLabel }}
        </button>
      </div>
    </template>
  </main>
</template>

<style scoped>
.detail-loading {
  padding: 80px 20px;
  text-align: center;
  color: var(--color-mute);
}
.action-bar__notice {
  flex: 1;
  text-align: center;
  font-size: 13px;
  color: var(--color-mute, #8a8178);
  padding: 12px 0;
}
.action-bar__btn--cancel {
  background: var(--color-canvas, #fff);
  color: var(--color-negative-darkest, #c2542e);
  border: 1px solid var(--color-negative-darkest, #c2542e);
}
.auction-card__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--color-line, #e8e0d6);
}
.auction-card__bidders {
  font-size: 13px;
  color: var(--color-mute, #8a8178);
}
.auction-card__link {
  border: 0;
  background: none;
  color: var(--color-primary, #c98a4b);
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  padding: 4px 0;
  white-space: nowrap;
}
</style>
