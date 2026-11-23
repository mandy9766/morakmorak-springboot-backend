<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useWallet } from '@/composables/useWallet'
import type { ChargeReady, WalletBalance } from '@/types/wallet'

type TossPaymentOptions = {
  amount: number
  orderId: string
  orderName: string
  customerKey: string
  successUrl: string
  failUrl: string
}

type TossPaymentsClient = {
  requestPayment: (method: string, options: TossPaymentOptions) => Promise<void>
}

declare global {
  interface Window {
    TossPayments?: (clientKey: string) => TossPaymentsClient
  }
}

const route = useRoute()
const router = useRouter()
const wallet = useWallet()
const initialAmount = Number(route.query.amount)
const amount = ref(Number.isFinite(initialAmount) && initialAmount > 0 ? initialAmount : 10000)
const balance = ref<WalletBalance | null>(null)
const error = ref('')
const done = ref(false)

const quickAmounts = [10000, 30000, 50000, 100000]
const canSubmit = computed(() => amount.value > 0 && !wallet.loading.value)

async function submit() {
  if (!canSubmit.value) return
  error.value = ''
  try {
    const ready = await wallet.prepareCharge(amount.value)
    if (ready.pgProvider.toUpperCase() === 'MOCK' || !ready.clientKey) {
      balance.value = await wallet.confirmCharge({
        paymentKey: `mock-${ready.orderId}`,
        orderId: ready.orderId,
        amount: ready.amount,
      })
      done.value = true
      return
    }
    await requestTossPayment(ready)
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '포인트 충전에 실패했어요.'
  }
}

async function requestTossPayment(ready: ChargeReady) {
  await loadTossPayments()
  if (!window.TossPayments) {
    throw new Error('Toss SDK is not loaded.')
  }
  const tossPayments = window.TossPayments(ready.clientKey)
  await tossPayments.requestPayment('카드', {
    amount: ready.amount,
    orderId: ready.orderId,
    orderName: ready.orderName,
    customerKey: ready.customerKey,
    successUrl: `${window.location.origin}/wallet/charge`,
    failUrl: `${window.location.origin}/wallet/charge`,
  })
}

function loadTossPayments(): Promise<void> {
  if (window.TossPayments) return Promise.resolve()
  return new Promise((resolve, reject) => {
    const existing = document.querySelector<HTMLScriptElement>('script[data-toss-payments]')
    if (existing) {
      existing.addEventListener('load', () => resolve(), { once: true })
      existing.addEventListener('error', reject, { once: true })
      return
    }
    const script = document.createElement('script')
    script.src = 'https://js.tosspayments.com/v1/payment'
    script.async = true
    script.dataset.tossPayments = 'true'
    script.onload = () => resolve()
    script.onerror = reject
    document.head.appendChild(script)
  })
}

async function confirmRedirectResult() {
  const paymentKey = String(route.query.paymentKey ?? '')
  const orderId = String(route.query.orderId ?? '')
  const paidAmount = Number(route.query.amount)
  const failMessage = String(route.query.message ?? '')
  if (failMessage && !paymentKey) {
    error.value = failMessage
    return
  }
  if (!paymentKey || !orderId || !Number.isFinite(paidAmount) || paidAmount <= 0) {
    return
  }
  try {
    balance.value = await wallet.confirmCharge({ paymentKey, orderId, amount: paidAmount })
    done.value = true
    amount.value = paidAmount
    await router.replace({ name: 'wallet-charge' })
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '포인트 충전에 실패했어요.'
  }
}

onMounted(confirmRedirectResult)
</script>

<template>
  <main class="shell shell--mypage-sub shell--action">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">포인트 충전</div>
      <div class="iconbtn__group" />
    </header>

    <section class="charge-panel">
      <span class="charge-panel__eyebrow">POINT CHARGE</span>
      <h1>입찰에 사용할 포인트를 충전해요</h1>
      <label class="charge-panel__label" for="charge-amount">충전 금액</label>
      <input id="charge-amount" v-model.number="amount" class="charge-panel__input" type="number" min="1000" step="1000" />
      <div class="charge-panel__quick">
        <button v-for="value in quickAmounts" :key="value" type="button" @click="amount = value">
          {{ value.toLocaleString('ko-KR') }}원
        </button>
      </div>
      <p v-if="error" class="charge-panel__error">{{ error }}</p>
      <p v-if="done && balance" class="charge-panel__done">
        충전 완료 · 사용 가능 {{ balance.available.toLocaleString('ko-KR') }}원
      </p>
    </section>

    <div class="action-bar">
      <button type="button" class="action-bar__btn action-bar__btn--secondary" @click="router.push({ name: 'wallet-ledger' })">내역</button>
      <button type="button" class="action-bar__btn action-bar__btn--primary" :disabled="!canSubmit" @click="submit">
        {{ wallet.loading.value ? '충전 중' : '충전하기' }}
      </button>
    </div>
  </main>
</template>

<style scoped>
.charge-panel { margin: 18px 20px; padding: 20px; border: 1px solid var(--color-line, #e8e0d6); border-radius: 8px; background: var(--color-surface, #fff); }
.charge-panel__eyebrow { color: var(--color-primary, #c98a4b); font-size: 13px; font-weight: 800; }
.charge-panel h1 { margin: 8px 0 18px; font-size: 20px; color: var(--color-ink); }
.charge-panel__label { display: block; margin-bottom: 6px; font-size: 13px; color: var(--color-mute); }
.charge-panel__input { width: 100%; box-sizing: border-box; border: 1px solid var(--color-line, #e8e0d6); border-radius: 8px; padding: 14px; font: inherit; font-size: 18px; font-weight: 800; }
.charge-panel__quick { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; margin-top: 12px; }
.charge-panel__quick button { border: 1px solid var(--color-line, #e8e0d6); background: var(--color-bg, #faf6f1); border-radius: 8px; padding: 10px; font-weight: 700; }
.charge-panel__error { color: #c2542e; font-size: 13px; }
.charge-panel__done { color: var(--color-positive-deep, #427b4a); font-size: 13px; font-weight: 800; }
</style>
