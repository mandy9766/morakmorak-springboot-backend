<!--
  src/views/BidHistoryView.vue
  입찰 내역 전체 — GET /api/auctions/{auctionId}/bids 페이지네이션.
-->
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { usePost } from '@/composables/usePost'
import { useAuction } from '@/composables/useAuction'
import type { BidHistoryItem } from '@/types/auction'
import { BID_STATUS_LABEL } from '@/types/auction'
import Pagination from '@/components/common/Pagination.vue'

const route = useRoute()
const router = useRouter()
const { fetchPostDetail } = usePost()
const { fetchBidHistory, loading } = useAuction()

const postId = computed(() => Number(route.params.postId))
const auctionId = ref<number | null>(null)
const bids = ref<BidHistoryItem[]>([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const error = ref('')

async function load(nextPage = 0) {
  error.value = ''
  try {
    if (auctionId.value === null) {
      const post = await fetchPostDetail(postId.value)
      if (!post.auction) {
        error.value = '경매 정보가 없는 게시글이에요.'
        return
      }
      auctionId.value = post.auction.auctionId
    }
    const result = await fetchBidHistory(auctionId.value, nextPage, 20)
    bids.value = result.content
    page.value = result.page
    totalPages.value = result.totalPages
    totalElements.value = result.totalElements
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '입찰 내역을 불러오지 못했어요.'
  }
}

function formatDate(value: string) {
  return new Date(value).toLocaleString('ko-KR', {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

onMounted(() => load(0))
</script>

<template>
  <main class="shell">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">입찰 내역 {{ totalElements ? `(${totalElements})` : '' }}</div>
      <div class="iconbtn__group" />
    </header>

    <div v-if="loading && bids.length === 0" class="state">불러오는 중</div>
    <div v-else-if="error" class="state state--error">
      {{ error }}<br />
      <button type="button" @click="load(page)">다시 시도</button>
    </div>
    <div v-else-if="bids.length === 0" class="state">아직 입찰이 없어요.</div>

    <template v-else>
      <ul class="list">
        <li v-for="bid in bids" :key="bid.bidId" class="list__item">
          <div class="list__main">
            <span class="list__price">{{ bid.bidPrice.toLocaleString('ko-KR') }}원</span>
            <span class="list__status" :class="`list__status--${bid.status.toLowerCase()}`">
              {{ BID_STATUS_LABEL[bid.status] }}
            </span>
          </div>
          <span class="list__time">{{ formatDate(bid.createdAt) }}</span>
        </li>
      </ul>
      <Pagination :page="page" :total-pages="totalPages" @change="load" />
    </template>
  </main>
</template>

<style scoped>
.state {
  padding: 80px 20px;
  text-align: center;
  color: var(--color-mute, #8a8178);
}

.list {
  list-style: none;
  margin: 0;
  padding: 8px 20px;
}

.list__item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 14px 0;
  border-bottom: 1px solid var(--color-line, #e8e0d6);
}

.list__main {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.list__price {
  font-weight: 700;
  font-size: 15px;
  min-width: 0;
  overflow-wrap: anywhere;
  word-break: break-word;
}

.list__status {
  font-size: 12px;
  border-radius: 999px;
  padding: 2px 8px;
  background: var(--color-bg, #faf6f1);
  color: var(--color-mute, #8a8178);
}

.list__status--winning,
.list__status--won {
  background: var(--color-primary, #c98a4b);
  color: #fff;
}

.list__time {
  color: var(--color-mute, #8a8178);
  font-size: 12px;
}
</style>
