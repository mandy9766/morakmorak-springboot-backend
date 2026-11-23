<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import BaseTabs from '@/components/common/BaseTabs.vue'
import Pagination from '@/components/common/Pagination.vue'
import { useMyPageLists } from '@/composables/useMyPageLists'
import type { MyPayment, MyPaymentStatusFilter, PaymentRole } from '@/types/mypageLists'

const router = useRouter()
const api = useMyPageLists()
const status = ref<MyPaymentStatusFilter>('')
const role = ref<PaymentRole>('PAYER')
const payments = ref<MyPayment[]>([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const error = ref('')

const statusTabs = [
  { value: '', label: '전체' },
  { value: 'HELD', label: '보관' },
  { value: 'SETTLED', label: '정산' },
  { value: 'REFUNDED', label: '환불' },
]
const roleTabs = [
  { value: 'PAYER', label: '결제' },
  { value: 'PAYEE', label: '정산' },
]

async function load(nextPage = 0) {
  error.value = ''
  try {
    const result = await api.fetchMyPayments(nextPage, status.value, role.value)
    payments.value = result.content
    page.value = result.page
    totalPages.value = result.totalPages
    totalElements.value = result.totalElements
  } catch {
    error.value = api.error.value || '결제 내역을 불러오지 못했어요.'
  }
}

function statusLabel(value: string) {
  return ({ HELD: '보관중', SETTLED: '정산완료', REFUNDED: '환불' } as Record<string, string>)[value] ?? value
}

watch([status, role], () => load(0))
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
      <div class="topbar__title">결제 내역 {{ totalElements ? `(${totalElements})` : '' }}</div>
      <div class="iconbtn__group" />
    </header>

    <BaseTabs v-model="role" :tabs="roleTabs" />
    <BaseTabs v-model="status" :tabs="statusTabs" />
    <div v-if="api.loading.value && payments.length === 0" class="state">불러오는 중</div>
    <div v-else-if="error" class="state state--error">{{ error }}<br /><button type="button" @click="load(page)">다시 시도</button></div>
    <div v-else-if="payments.length === 0" class="state">결제 내역이 없어요.</div>
    <template v-else>
      <ul class="list">
        <li v-for="payment in payments" :key="payment.paymentId" class="list__item" @click="router.push({ name: 'post-detail', params: { postId: payment.postId } })">
          <div>
            <strong>{{ payment.title }}</strong>
            <p>{{ statusLabel(payment.status) }}<span v-if="payment.refundReason"> · {{ payment.refundReason }}</span></p>
          </div>
          <div class="list__side">{{ payment.amount.toLocaleString('ko-KR') }}원</div>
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
.list__side { text-align: right; white-space: nowrap; font-weight: 800; }
</style>
