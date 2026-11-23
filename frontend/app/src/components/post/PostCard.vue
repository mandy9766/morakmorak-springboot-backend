<!--
  components/post/PostCard.vue
  나눔/경매 공통 게시글 카드. tradeType 으로 분기.
  - 경매 카드: 현재가 + 즉시구매가 + 실시간 카운트다운 (OPEN + auctionEndAt 있을 때)
  - 카운트다운은 1초 간격 setInterval, unmount 시 정리
  - 1시간 미만이면 urgent 스타일 (빨간색)
  - 찜 토글은 props.isFavorite + emit('toggle-favorite')
-->
<script setup lang="ts">
import { computed, ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import type { Post } from '@/types/post'
import { mediaUrl } from '@/utils/media'

const props = defineProps<{
  post: Post
  isFavorite: boolean
}>()

const emit = defineEmits<{
  (e: 'toggle-favorite', post: Post): void
}>()

const router = useRouter()

const isAuction = computed(() => props.post.tradeType === 'AUCTION')
const isOpen = computed(() => props.post.status === 'OPEN')
const isUnavailable = computed(() => !isOpen.value)
const isLiveAuction = computed(
  () => isAuction.value && isOpen.value && !!props.post.auctionEndAt,
)

/* ---------- 카운트다운 ---------- */
const now = ref(Date.now())
let timerId: number | undefined
onMounted(() => {
  if (isLiveAuction.value) {
    timerId = window.setInterval(() => { now.value = Date.now() }, 1000)
  }
})
onBeforeUnmount(() => {
  if (timerId !== undefined) window.clearInterval(timerId)
})

interface Countdown { text: string; urgent: boolean; ended: boolean }
const countdown = computed<Countdown>(() => {
  if (!props.post.auctionEndAt) return { text: '—', urgent: false, ended: false }
  const diff = new Date(props.post.auctionEndAt).getTime() - now.value
  if (diff <= 0) return { text: '종료', urgent: false, ended: true }
  const HOUR = 3600_000
  const DAY = 24 * HOUR
  const d = Math.floor(diff / DAY)
  const h = Math.floor((diff % DAY) / HOUR)
  const m = Math.floor((diff % HOUR) / 60_000)
  const s = Math.floor((diff % 60_000) / 1000)
  const pad = (n: number) => (n < 10 ? '0' + n : '' + n)
  const text = d > 0 ? `${d}일 ${pad(h)}:${pad(m)}:${pad(s)}` : `${pad(h)}:${pad(m)}:${pad(s)}`
  return { text, urgent: diff < HOUR, ended: false }
})

/* ---------- 상태 라벨 ---------- */
const STATUS_LABEL: Record<string, string> = {
  OPEN: '거래가능',
  RESERVED: '예약중',
  IN_TRADE: '거래중',
  COMPLETED: '거래완료',
  CANCELED: '취소됨',
}
const statusLabel = computed(() => STATUS_LABEL[props.post.status] ?? props.post.status)

const statusClass = computed(() => {
  switch (props.post.status) {
    case 'OPEN': return 'b-status--open'
    case 'RESERVED': return 'b-status--reserved'
    case 'IN_TRADE': return 'b-status--in-trade'
    case 'COMPLETED': return 'b-status--completed'
    case 'CANCELED': return 'b-status--canceled'
    default: return 'b-status--open'
  }
})

/* ---------- 포매팅 ---------- */
function formatPrice(n: number | null | undefined): string {
  if (n == null) return ''
  return '₩' + n.toLocaleString('ko-KR')
}

const relativeTime = computed(() => {
  const diff = Date.now() - new Date(props.post.createdAt).getTime()
  const m = 60_000, h = 3600_000, d = 24 * h
  if (diff < m) return '방금 전'
  if (diff < h) return `${Math.floor(diff / m)}분 전`
  if (diff < d) return `${Math.floor(diff / h)}시간 전`
  if (diff < 7 * d) return `${Math.floor(diff / d)}일 전`
  return new Date(props.post.createdAt).toLocaleDateString('ko-KR', {
    month: 'long', day: 'numeric',
  })
})

/* ---------- 액션 ---------- */
function openDetail() {
  router.push({ name: 'post-detail', params: { postId: String(props.post.postId) } })
}
function onHeart(e: Event) {
  e.preventDefault()
  e.stopPropagation()
  emit('toggle-favorite', props.post)
}

/* ---------- 하트 pop 애니메이션 ---------- */
const popping = ref(false)
function triggerPop() {
  popping.value = true
  window.setTimeout(() => (popping.value = false), 280)
}
function handleFavoriteClick(e: Event) {
  triggerPop()
  onHeart(e)
}
</script>

<template>
  <a
    href="#"
    class="post-card"
    :class="{ 'post-card--unavailable': isUnavailable }"
    @click.prevent="openDetail"
  >
    <!-- Thumbnail -->
    <div class="post-thumb">
      <img v-if="post.thumbnailUrl" :src="mediaUrl(post.thumbnailUrl)" :alt="post.title" />
      <div v-else class="post-thumb__placeholder" aria-hidden="true" />
      <div v-if="isUnavailable" class="post-thumb__status">{{ statusLabel }}</div>
    </div>

    <!-- Body -->
    <div class="post-body">
      <div class="post-badges">
        <span class="b-trade" :class="isAuction ? 'b-trade--auction' : 'b-trade--donation'">
          {{ isAuction ? '경매' : '나눔' }}
        </span>
        <span class="b-status" :class="statusClass">{{ statusLabel }}</span>
      </div>

      <div class="post-title">{{ post.title }}</div>

      <!-- Auction price row -->
      <div v-if="isAuction" class="post-price-row">
        <span class="price-big">{{ formatPrice(post.currentPrice) }}</span>
        <span v-if="post.buyNowPrice" class="price-sub">
          즉시 <strong>{{ formatPrice(post.buyNowPrice) }}</strong>
        </span>
      </div>

      <div class="post-meta">
        <!-- 경매 카운트다운 -->
        <span
          v-if="isLiveAuction"
          class="countdown"
          :class="{ 'countdown--urgent': countdown.urgent }"
        >
          <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <circle cx="12" cy="12" r="10" />
            <polyline points="12 6 12 12 16 14" />
          </svg>
          <span>{{ countdown.text }}</span>
        </span>
        <span>{{ post.region }}</span>
        <span class="post-meta__dot" aria-hidden="true" />
        <span>{{ relativeTime }}</span>
      </div>

      <div class="post-stats">
        <span class="post-stats__item">
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" />
          </svg>
          <span>{{ post.favoriteCount }}</span>
        </span>
        <!-- 나눔 전용: 신청자 수 -->
        <span v-if="!isAuction" class="post-stats__item">
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
            <circle cx="9" cy="7" r="4" />
          </svg>
          <span>신청 {{ post.applicationCount ?? 0 }}</span>
        </span>
        <!-- 경매 전용: 입찰 수 -->
        <span v-else class="post-stats__item">
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="m14 13-7.5 7.5a2.121 2.121 0 0 1-3-3L11 10" />
            <path d="m16 16 6-6" /><path d="m8 8 6-6" />
            <path d="m9 7 8 8" /><path d="m21 11-8-8" />
          </svg>
          <span>입찰 {{ post.bidCount ?? 0 }}</span>
        </span>
        <span class="post-stats__item">
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" /><circle cx="12" cy="12" r="3" />
          </svg>
          <span>{{ post.viewCount }}</span>
        </span>
      </div>
    </div>

    <!-- Heart -->
    <button
      type="button"
      class="heart-btn"
      :class="{ 'heart-btn--active': isFavorite, 'heart-btn--pop': popping }"
      :aria-label="isFavorite ? '찜 취소' : '찜하기'"
      @click="handleFavoriteClick"
    >
      <svg width="20" height="20" viewBox="0 0 24 24"
           :fill="isFavorite ? 'currentColor' : 'none'"
           stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" />
      </svg>
    </button>
  </a>
</template>

<style scoped>
/* 카드 스타일 — assets/main.css 의 .post-card 와 동일. */
.post-card {
  display: grid; grid-template-columns: 96px 1fr; gap: 14px;
  padding: 14px 20px;
  text-decoration: none; color: inherit;
  background: var(--color-canvas);
  border-top: 1px solid rgba(26, 18, 11, 0.05);
  cursor: pointer; position: relative;
  transition: background 160ms var(--ease-soft), transform 140ms var(--ease-soft);
}
.post-card:hover { background: rgba(232, 184, 150, 0.08); }
/* 클릭 순간 행 전체가 살짝 눌리는 촉감 — 레이아웃은 그대로 */
.post-card:active { transform: scale(0.99); }
.post-card--unavailable { opacity: 0.55; }

.post-thumb {
  width: 96px; height: 96px;
  border-radius: 14px;
  background: var(--color-canvas-soft);
  overflow: hidden; position: relative;
  display: grid; place-items: center; flex-shrink: 0;
}
/* hover 시 썸네일만 부드럽게 줌 — overflow:hidden 으로 라운드 안에서 확대 */
.post-thumb img {
  width: 100%; height: 100%; object-fit: cover;
  transition: transform 360ms var(--ease-soft);
}
.post-card:hover .post-thumb img { transform: scale(1.05); }
.post-thumb__placeholder {
  width: 100%; height: 100%;
  background: linear-gradient(135deg, var(--color-canvas-soft), var(--color-primary-pale));
}
.post-thumb__status {
  position: absolute; inset: 0;
  background: rgba(26, 18, 11, 0.5);
  color: var(--color-canvas);
  display: grid; place-items: center;
  font-weight: 700; font-size: 13px;
}

.post-body { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.post-badges { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; margin-bottom: 2px; }
.b-trade {
  display: inline-flex; align-items: center; gap: 4px;
  height: 22px; padding: 0 8px;
  border-radius: 9999px; font-size: 11.5px; font-weight: 700;
}
.b-trade--donation { background: var(--color-primary); color: var(--color-on-primary); }
.b-trade--auction  { background: var(--color-ink); color: var(--color-canvas); }
.b-status {
  display: inline-flex; align-items: center;
  height: 22px; padding: 0 8px;
  border-radius: 9999px; font-size: 11.5px; font-weight: 600;
}
.b-status--open       { background: #d8ecd8; color: var(--color-positive-deep); }
.b-status--reserved   { background: #fbe9bd; color: var(--color-warning-content); }
.b-status--in-trade   { background: #fbe9bd; color: var(--color-warning-content); }
.b-status--completed  { background: var(--color-canvas-soft); color: var(--color-mute); }
.b-status--canceled   { background: #f2dede; color: var(--color-negative-darkest); }

.post-title {
  font-family: var(--font-body); font-size: 15px; line-height: 21px;
  font-weight: 600; color: var(--color-ink); letter-spacing: -0.01em;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical;
  overflow: hidden;
}

.post-price-row { display: flex; align-items: baseline; gap: 8px; margin-top: 2px; min-width: 0; flex-wrap: wrap; }
.price-big { font-size: 17px; font-weight: 700; color: var(--color-ink); min-width: 0; overflow-wrap: anywhere; word-break: break-word; }
.price-sub { font-size: 11.5px; color: var(--color-mute); font-weight: 500; min-width: 0; overflow-wrap: anywhere; word-break: break-word; }
.price-sub strong { color: var(--color-body); font-weight: 600; overflow-wrap: anywhere; word-break: break-word; }

.countdown {
  display: inline-flex; align-items: center; gap: 4px;
  height: 22px; padding: 0 8px;
  border-radius: 9999px;
  font-size: 11.5px; font-weight: 700;
  background: var(--color-canvas-soft); color: var(--color-body);
  font-variant-numeric: tabular-nums;
}
.countdown--urgent {
  background: #fbe6e6; color: var(--color-negative-darkest);
  animation: pulseUrgent 1.6s ease-in-out infinite;
}
@keyframes pulseUrgent {
  0%, 100% { opacity: 1; } 50% { opacity: 0.7; }
}

.post-meta {
  display: flex; align-items: center; gap: 6px;
  font-size: 12.5px; color: var(--color-mute);
  margin-top: 2px;
}
.post-meta__dot { width: 3px; height: 3px; background: currentColor; border-radius: 50%; opacity: 0.5; }

.post-stats {
  display: flex; align-items: center; gap: 10px;
  margin-top: 6px;
  font-size: 12.5px; color: var(--color-body); font-weight: 500;
}
.post-stats__item { display: inline-flex; align-items: center; gap: 3px; }
.post-stats__item svg { color: var(--color-mute); }

.heart-btn {
  position: absolute; top: 14px; right: 16px;
  width: 34px; height: 34px;
  border: 0; background: transparent;
  border-radius: 50%; cursor: pointer;
  color: var(--color-mute);
  display: grid; place-items: center;
  transition: color 120ms ease, transform 120ms ease, background 120ms ease;
}
.heart-btn:hover { background: rgba(26, 18, 11, 0.05); }
.heart-btn--active { color: var(--color-negative-deep); }
.heart-btn--pop { animation: heartPop 280ms ease-out; }
@keyframes heartPop {
  0% { transform: scale(1); }
  40% { transform: scale(1.28); }
  100% { transform: scale(1); }
}

@media (prefers-reduced-motion: reduce) {
  .post-card, .post-thumb img { transition: background 120ms ease; }
  .post-card:active { transform: none; }
  .post-card:hover .post-thumb img { transform: none; }
}
</style>
