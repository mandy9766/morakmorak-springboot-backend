<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import Pagination from '@/components/common/Pagination.vue'
import { useWallet } from '@/composables/useWallet'
import type { PointLedger } from '@/types/wallet'

const router = useRouter()
const wallet = useWallet()
const ledgers = ref<PointLedger[]>([])
const page = ref(0)
const totalPages = ref(0)
const error = ref('')

onMounted(() => load(0))

async function load(nextPage = 0) {
  error.value = ''
  try {
    const result = await wallet.fetchLedger(nextPage, 20)
    ledgers.value = result.content
    page.value = result.page
    totalPages.value = result.totalPages
  } catch {
    error.value = wallet.error.value || '포인트 내역을 불러오지 못했어요.'
  }
}

function typeLabel(type: string) {
  return ({ DEPOSIT: '충전', HOLD: '입찰 보관', RELEASE: '보관 해제', SETTLE: '정산', BUYNOW: '즉시구매 보관' } as Record<string, string>)[type] ?? type
}

function ledgerLabel(ledger: PointLedger) {
  if (ledger.type === 'SETTLE') {
    return ledger.direction === 'IN' ? '판매 정산' : '구매 확정'
  }
  return typeLabel(ledger.type)
}

function signedAmount(ledger: PointLedger) {
  return ledger.signedAmount ?? ledger.amount
}

function amountLabel(ledger: PointLedger) {
  const value = signedAmount(ledger)
  const prefix = value > 0 ? '+' : value < 0 ? '-' : ''
  return `${prefix}${Math.abs(value).toLocaleString('ko-KR')}원`
}

function amountClass(ledger: PointLedger) {
  const value = signedAmount(ledger)
  return {
    'ledger-row__amount--in': value > 0,
    'ledger-row__amount--out': value < 0,
  }
}

function dateLabel(value: string) {
  const date = new Date(value)
  return `${date.getFullYear()}.${`${date.getMonth() + 1}`.padStart(2, '0')}.${`${date.getDate()}`.padStart(2, '0')}`
}
</script>

<template>
  <main class="shell shell--mypage-sub">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">포인트 내역</div>
      <button type="button" class="topbar__text" @click="router.push({ name: 'wallet-charge' })">충전</button>
    </header>

    <div v-if="wallet.loading.value && ledgers.length === 0" class="state">불러오는 중</div>
    <div v-else-if="error" class="state state--error">{{ error }}<br /><button type="button" @click="load(page)">다시 시도</button></div>
    <div v-else-if="ledgers.length === 0" class="state">포인트 내역이 없어요.</div>

    <template v-else>
      <ul class="ledger-list">
        <li v-for="ledger in ledgers" :key="ledger.ledgerId" class="ledger-row">
          <div>
            <strong>{{ ledgerLabel(ledger) }}</strong>
            <p>{{ dateLabel(ledger.createdAt) }}<span v-if="ledger.refType"> · {{ ledger.refType }} #{{ ledger.refId }}</span></p>
          </div>
          <span class="ledger-row__amount" :class="amountClass(ledger)">{{ amountLabel(ledger) }}</span>
        </li>
      </ul>
      <Pagination :page="page" :total-pages="totalPages" @change="load" />
    </template>
  </main>
</template>

<style scoped>
.topbar__text { border: 0; background: transparent; color: var(--color-primary, #c98a4b); font-weight: 800; }
.state { padding: 80px 20px; text-align: center; color: var(--color-mute); }
.ledger-list { list-style: none; margin: 0; padding: 8px 20px 24px; }
.ledger-row { display: flex; justify-content: space-between; gap: 12px; padding: 14px 0; border-bottom: 1px solid var(--color-line, #e8e0d6); }
.ledger-row strong { display: block; font-size: 15px; color: var(--color-ink); }
.ledger-row p { margin: 4px 0 0; color: var(--color-mute); font-size: 12px; }
.ledger-row__amount { white-space: nowrap; font-weight: 800; color: var(--color-ink); }
.ledger-row__amount--in { color: var(--color-positive-deep, #427b4a); }
.ledger-row__amount--out { color: #c2542e; }
</style>
