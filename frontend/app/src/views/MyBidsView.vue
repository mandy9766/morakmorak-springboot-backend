<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import BaseTabs from '@/components/common/BaseTabs.vue'
import Pagination from '@/components/common/Pagination.vue'
import { useMyPageLists } from '@/composables/useMyPageLists'
import type { MyBid, MyBidStatusFilter } from '@/types/mypageLists'
import { BID_STATUS_LABEL } from '@/types/auction'

const router = useRouter()
const api = useMyPageLists()
const status = ref<MyBidStatusFilter>('')
const bids = ref<MyBid[]>([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const error = ref('')

const tabs = [
  { value: '', label: '전체' },
  { value: 'WINNING', label: '최고가' },
  { value: 'OUTBID', label: '밀려남' },
  { value: 'WON', label: '낙찰' },
  { value: 'LOST', label: '유찰' },
]

async function load(nextPage = 0) {
  error.value = ''
  try {
    const result = await api.fetchMyBids(nextPage, status.value)
    bids.value = result.content
    page.value = result.page
    totalPages.value = result.totalPages
    totalElements.value = result.totalElements
  } catch {
    error.value = api.error.value || '내 입찰을 불러오지 못했어요.'
  }
}

function formatDate(value: string) {
  return new Date(value).toLocaleString('ko-KR', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

watch(status, () => load(0))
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
      <div class="topbar__title">경매 신청 내역</div>
      <div class="iconbtn__group" />
    </header>

    <BaseTabs v-model="status" :tabs="tabs" />
    <div v-if="api.loading.value && bids.length === 0" class="state">불러오는 중</div>
    <div v-else-if="error" class="state state--error">{{ error }}<br /><button type="button" @click="load(page)">다시 시도</button></div>
    <div v-else-if="bids.length === 0" class="state">입찰한 경매가 없어요.</div>
    <template v-else>
      <ul class="list">
        <li v-for="bid in bids" :key="bid.auctionId" class="list__item" @click="router.push({ name: 'auction-detail', params: { postId: bid.postId } })">
          <div>
            <strong>{{ bid.title }}</strong>
            <p>{{ formatDate(bid.bidAt) }} 입찰 · 마감 {{ formatDate(bid.endAt) }}</p>
          </div>
          <div class="list__side">
            <span>{{ bid.myBidPrice.toLocaleString('ko-KR') }}원</span>
            <em>{{ BID_STATUS_LABEL[bid.bidStatus] ?? bid.bidStatus }}</em>
          </div>
        </li>
      </ul>
      <Pagination :page="page" :total-pages="totalPages" @change="load" />
    </template>
  </main>
</template>

<style scoped>
.state { padding: 80px 20px; text-align: center; color: var(--color-mute); }
.list { list-style: none; margin: 0; padding: 8px 20px; }
.list__item { display: flex; justify-content: space-between; gap: 12px; padding: 14px 0; border-bottom: 1px solid var(--color-line, #e8e0d6); cursor: pointer; }
.list__item strong { display: block; font-size: 15px; }
.list__item p { margin: 4px 0 0; color: var(--color-mute); font-size: 12px; }
.list__side { text-align: right; white-space: nowrap; }
.list__side span { display: block; font-weight: 800; }
.list__side em { display: inline-block; margin-top: 4px; font-style: normal; font-size: 12px; color: var(--color-primary, #c98a4b); }
</style>
