<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Pagination from '@/components/common/Pagination.vue'
import { useMyPageLists } from '@/composables/useMyPageLists'
import { mediaUrl } from '@/utils/media'
import type { MyTrade, MyTradeRole, MyTradeStatusFilter } from '@/types/mypageLists'

const router = useRouter()
const route = useRoute()
const api = useMyPageLists()
const status = ref<MyTradeStatusFilter>((route.query.status as MyTradeStatusFilter) || '')
const role = ref<MyTradeRole>((route.query.role as MyTradeRole) || 'BUYER')
const trades = ref<MyTrade[]>([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const error = ref('')
const roleCounts = ref<Record<MyTradeRole, number>>({ SELLER: 0, BUYER: 0 })
const statusCounts = ref<Record<'ALL' | MyTradeStatusFilter, number>>({
  ALL: 0,
  IN_TRADE: 0,
  COMPLETED: 0,
  CANCELED: 0,
  '': 0,
})

const statusTabs: Array<{ value: MyTradeStatusFilter, label: string }> = [
  { value: '', label: '전체' },
  { value: 'IN_TRADE', label: '진행중' },
  { value: 'COMPLETED', label: '완료' },
  { value: 'CANCELED', label: '취소' },
]
const roleTabs: Array<{ value: MyTradeRole, label: string }> = [
  { value: 'SELLER', label: '내가 올린' },
  { value: 'BUYER', label: '내가 받은' },
]

async function load(nextPage = 0) {
  error.value = ''
  try {
    const result = await api.fetchMyTrades(nextPage, status.value, role.value)
    trades.value = result.content
    page.value = result.page
    totalPages.value = result.totalPages
    totalElements.value = result.totalElements
  } catch {
    error.value = api.error.value || '내 거래를 불러오지 못했어요.'
  }
}

async function loadCounts() {
  try {
    const [seller, buyer, all, inTrade, completed, canceled] = await Promise.all([
      api.fetchMyTrades(0, '', 'SELLER', 1),
      api.fetchMyTrades(0, '', 'BUYER', 1),
      api.fetchMyTrades(0, '', role.value, 1),
      api.fetchMyTrades(0, 'IN_TRADE', role.value, 1),
      api.fetchMyTrades(0, 'COMPLETED', role.value, 1),
      api.fetchMyTrades(0, 'CANCELED', role.value, 1),
    ])
    roleCounts.value = {
      SELLER: seller.totalElements,
      BUYER: buyer.totalElements,
    }
    statusCounts.value = {
      ALL: all.totalElements,
      '': all.totalElements,
      IN_TRADE: inTrade.totalElements,
      COMPLETED: completed.totalElements,
      CANCELED: canceled.totalElements,
    }
  } catch {
    // 목록 로딩 에러 표시는 load()가 담당한다.
  }
}

function statusLabel(value: string) {
  return ({ IN_TRADE: '거래 진행', COMPLETED: '거래 완료', CANCELED: '취소됨' } as Record<string, string>)[value] ?? value
}

function statusClass(value: string) {
  return `pill-status--${value.toLowerCase().replaceAll('_', '-')}`
}

function roleLabel(value: MyTradeRole) {
  return value === 'SELLER' ? '내가 올린' : '내가 받은'
}

function tradeTypeLabel(value: string) {
  return value === 'DONATION' ? '나눔' : '경매'
}

function tradeTypeClass(value: string) {
  return value === 'DONATION' ? 'pill-trade--donation' : 'pill-trade--auction'
}

function priceLabel(trade: MyTrade) {
  return trade.tradeType === 'DONATION' ? '무료 나눔' : `${trade.finalPrice.toLocaleString('ko-KR')}원`
}

function tradeDate(trade: MyTrade) {
  const value = trade.completedAt || trade.canceledAt || trade.createdAt
  const date = new Date(value)
  const year = date.getFullYear()
  const month = `${date.getMonth() + 1}`.padStart(2, '0')
  const day = `${date.getDate()}`.padStart(2, '0')
  return `${year}.${month}.${day}`
}

function hasTempDelta(trade: MyTrade) {
  return trade.status === 'COMPLETED' && typeof trade.tempDelta === 'number' && trade.tempDelta > 0
}

function tempDeltaLabel(trade: MyTrade) {
  if (!hasTempDelta(trade)) return ''
  return `+${trade.tempDelta!.toFixed(1)}°C`
}

function openTrade(trade: MyTrade) {
  if (trade.status === 'IN_TRADE' && trade.chatRoomId) {
    router.push({ name: 'chat-room', params: { chatRoomId: trade.chatRoomId } })
    return
  }
  if (trade.status === 'COMPLETED') {
    router.push({ name: 'trade-thanks', params: { tradeId: trade.tradeId } })
    return
  }
  router.push({ name: 'post-detail', params: { postId: trade.postId } })
}

watch(status, () => load(0))
watch(role, () => {
  loadCounts()
  load(0)
})
onMounted(() => {
  loadCounts()
  load(0)
})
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
      <div class="topbar__title">내 거래</div>
      <div class="iconbtn__group" />
    </header>

    <section class="trade-panel">
      <div class="trade-role-tabs" role="tablist" aria-label="거래 역할">
        <button
          v-for="tab in roleTabs"
          :key="tab.value"
          type="button"
          class="trade-role-tabs__btn"
          :class="{ 'trade-role-tabs__btn--active': role === tab.value }"
          @click="role = tab.value"
        >
          <span>{{ tab.label }}</span>
          <strong>{{ roleCounts[tab.value] }}</strong>
        </button>
      </div>

      <div class="trade-status-tabs" role="tablist" aria-label="거래 상태">
        <button
          v-for="tab in statusTabs"
          :key="tab.value"
          type="button"
          class="trade-status-tabs__btn"
          :class="{ 'trade-status-tabs__btn--active': status === tab.value }"
          @click="status = tab.value"
        >
          <span>{{ tab.label }}</span>
          <strong>{{ statusCounts[tab.value || 'ALL'] }}</strong>
        </button>
      </div>

      <div v-if="api.loading.value && trades.length === 0" class="mp-empty trade-panel__empty">
        <p class="mp-empty__desc">거래 내역을 불러오는 중이에요.</p>
      </div>
      <div v-else-if="error" class="mp-empty trade-panel__empty">
        <h2 class="mp-empty__title">내 거래를 불러오지 못했어요</h2>
        <p class="mp-empty__desc">{{ error }}</p>
        <button type="button" class="mp-empty__btn" @click="load(page)">다시 시도</button>
      </div>
      <div v-else-if="trades.length === 0" class="mp-empty trade-panel__empty">
        <div class="mp-empty__icon" aria-hidden="true">
          <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M8 6h13" />
            <path d="M8 12h13" />
            <path d="M8 18h13" />
            <path d="M3 6h.01" />
            <path d="M3 12h.01" />
            <path d="M3 18h.01" />
          </svg>
        </div>
        <h2 class="mp-empty__title">거래 내역이 없어요</h2>
        <p class="mp-empty__desc">나눔 신청이 선택되거나 경매에 낙찰되면 여기에 표시돼요.</p>
      </div>

      <template v-else>
        <button
          v-for="trade in trades"
          :key="trade.tradeId"
          type="button"
          class="list-row trade-row"
          :class="{ 'trade-row--dim': trade.status === 'CANCELED' }"
          @click="openTrade(trade)"
        >
          <span class="list-row__thumb">
            <img v-if="trade.thumbnailUrl" :src="mediaUrl(trade.thumbnailUrl)" :alt="trade.title" />
            <svg v-else viewBox="0 0 64 64" role="img" aria-label="게시글 이미지 없음">
              <rect width="64" height="64" rx="12" fill="#f3f3f5" />
              <path d="M18 42l9-10 7 7 5-6 8 9H18z" fill="#d8b89a" />
              <circle cx="24" cy="24" r="5" fill="#e8b896" />
            </svg>
          </span>

          <span class="list-row__body">
            <span class="list-row__head">
              <span class="pill-trade" :class="tradeTypeClass(trade.tradeType)">
                {{ tradeTypeLabel(trade.tradeType) }}
              </span>
              <span class="pill-role">{{ roleLabel(trade.myRole) }}</span>
              <span class="pill-status" :class="statusClass(trade.status)">
                {{ statusLabel(trade.status) }}
              </span>
            </span>
            <strong class="list-row__title">{{ trade.title }}</strong>
            <span class="list-row__sub">
              <span>{{ trade.counterpartNickname }}</span>
              <template v-if="trade.counterpartRegion">
                <span class="list-row__sub-dot" />
                <span>{{ trade.counterpartRegion }}</span>
              </template>
              <span class="list-row__sub-dot" />
              <span>{{ tradeDate(trade) }}</span>
            </span>
          </span>

          <span class="list-row__right">
            <span
              class="list-row__price"
              :class="{ 'list-row__price--mute': trade.tradeType === 'DONATION' }"
            >
              {{ priceLabel(trade) }}
            </span>
            <span v-if="hasTempDelta(trade)" class="list-row__temp-delta">
              {{ tempDeltaLabel(trade) }}
            </span>
          </span>
        </button>
        <div class="trade-pagination">
          <Pagination :page="page" :total-pages="totalPages" @change="load" />
        </div>
      </template>
    </section>
  </main>
</template>

<style scoped>
.trade-panel {
  margin: 0 0 24px;
  border-top: 0;
  border-bottom: 0;
  border-left: 0;
  border-right: 0;
  border-radius: 0;
  background: var(--color-canvas);
  overflow: visible;
}

.trade-role-tabs {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  background: var(--color-canvas);
}

.trade-role-tabs__btn {
  height: 52px;
  border: 0;
  border-bottom: 1px solid rgba(20, 17, 13, 0.06);
  background: #eeeae4;
  color: var(--color-mute, #8f877c);
  font: inherit;
  font-size: 15px;
  font-weight: 800;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  border-radius: 0;
}

.trade-role-tabs__btn + .trade-role-tabs__btn {
  border-left: 1px solid rgba(20, 17, 13, 0.06);
}

.trade-role-tabs__btn--active {
  position: relative;
  border-bottom: 0;
  background: var(--color-canvas);
  color: var(--color-ink);
  box-shadow: inset 0 3px 0 var(--color-primary, #e8b896);
}

.trade-role-tabs__btn strong,
.trade-status-tabs__btn strong {
  font-size: .85em;
}

.trade-status-tabs {
  display: flex;
  justify-content: flex-start;
  gap: 8px;
  padding: 14px 18px;
  border-bottom: 1px solid rgba(20, 17, 13, 0.06);
  overflow-x: auto;
  scrollbar-width: none;
}

.trade-status-tabs::-webkit-scrollbar {
  display: none;
}

.trade-status-tabs__btn {
  height: 34px;
  border: 0;
  border-radius: 12px;
  padding: 0 12px;
  background: #f3f3f5;
  color: var(--color-mute, #8f877c);
  font: inherit;
  font-size: 12.5px;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  justify-content: center;
  white-space: nowrap;
  flex: 0 0 auto;
  cursor: pointer;
}

.trade-status-tabs__btn--active {
  background: var(--color-primary, #e8b896);
  color: var(--color-ink);
  font-weight: 600;
  box-shadow: 0 8px 18px rgba(232, 184, 150, .35);
}

.trade-row {
  width: 100%;
  border: 0;
  border-top: 1px solid rgba(20, 17, 13, 0.05);
  font: inherit;
  text-align: left;
  grid-template-columns: 64px minmax(0, 1fr) auto;
  gap: 14px;
  padding: 14px 20px;
  align-items: center;
  border-radius: 0;
  appearance: none;
}

.trade-status-tabs + .trade-row {
  border-top: 0;
}

.trade-row .list-row__body {
  min-width: 0;
  text-align: left;
}

.trade-row--dim {
  opacity: .62;
}

.list-row__thumb img {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
}

.list-row__thumb {
  width: 64px;
  height: 64px;
  border-radius: 12px;
  flex-shrink: 0;
}

.list-row__head {
  gap: 6px;
  margin-bottom: 4px;
}

.list-row__title {
  display: block;
  font-size: 14.5px;
  line-height: 20px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.list-row__sub {
  margin-top: 2px;
  font-size: 12.5px;
  line-height: 18px;
  color: var(--color-mute);
  min-width: 0;
  overflow: hidden;
  text-align: left;
  white-space: nowrap;
}

.list-row__right {
  gap: 4px;
  justify-content: center;
}

.list-row__price {
  font-size: 14px;
  line-height: 20px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.list-row__temp-delta {
  color: var(--color-positive-deep);
  font-size: 11px;
  font-weight: 700;
  line-height: 16px;
  white-space: nowrap;
}

.pill-trade,
.pill-role,
.pill-status {
  height: 20px;
  padding: 0 8px;
  font-size: 11px;
  font-weight: 700;
}

.trade-panel__empty {
  border-top: 1px solid rgba(20, 17, 13, 0.06);
}

.trade-pagination {
  padding: 10px 0 22px;
  border-top: 1px solid rgba(20, 17, 13, 0.05);
}

@media (max-width: 380px) {
  .trade-status-tabs {
    gap: 6px;
    padding: 12px 14px;
  }

  .trade-status-tabs__btn {
    height: 32px;
    padding: 0 10px;
    font-size: 12px;
  }

  .trade-row {
    gap: 12px;
    padding: 14px 14px;
  }

  .list-row__right {
    min-width: 58px;
  }
}
</style>
