<!--
  src/views/TradeCompleteView.vue
  거래 구매확정/취소 — PATCH /api/trades/{tradeId}/complete|cancel.
-->
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useTrade } from '@/composables/useTrade'
import type { TradeCancelReason } from '@/types/trade'
import { TRADE_CANCEL_REASON_LABEL } from '@/types/trade'

const route = useRoute()
const router = useRouter()
const trade = useTrade()

const mode = ref<'complete' | 'cancel'>('complete')
const reason = ref<TradeCancelReason>('MUTUAL_AGREEMENT')
const detail = ref('')
const doneMessage = ref('')
const localError = ref('')

const tradeId = computed(() => Number(route.params.tradeId))
const postId = computed(() => route.query.postId ? Number(route.query.postId) : null)
const reasonOptions = computed(() => Object.entries(TRADE_CANCEL_REASON_LABEL) as Array<[TradeCancelReason, string]>)
const isSubmitting = computed(() => trade.loading.value)
const errorMessage = computed(() => localError.value || trade.error.value)

async function complete() {
  localError.value = ''
  try {
    await trade.completeTrade(tradeId.value)
    doneMessage.value = '구매 확정이 완료됐어요.'
  } catch (e) {
    localError.value = e instanceof HttpError ? e.message : '구매 확정에 실패했어요.'
  }
}

async function cancel() {
  localError.value = ''
  try {
    await trade.cancelTrade(tradeId.value, { reason: reason.value, detail: detail.value.trim() || undefined })
    doneMessage.value = '거래가 취소됐어요. 보관 중인 결제금은 환불 처리됩니다.'
  } catch (e) {
    localError.value = e instanceof HttpError ? e.message : '거래 취소에 실패했어요.'
  }
}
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
      <div class="topbar__title">거래 확인</div>
      <div class="iconbtn__group" />
    </header>

    <section class="trade-panel">
      <span class="trade-panel__eyebrow">거래 번호 {{ tradeId }}</span>
      <h1 class="trade-panel__title">거래 상태를 확정해 주세요</h1>
      <p class="trade-panel__desc">구매 확정 시 결제금이 판매자에게 정산되고 게시글과 경매가 완료 처리됩니다.</p>

      <div class="segmented" role="tablist">
        <button type="button" :class="{ active: mode === 'complete' }" @click="mode = 'complete'">구매 확정</button>
        <button type="button" :class="{ active: mode === 'cancel' }" @click="mode = 'cancel'">거래 취소</button>
      </div>

      <template v-if="mode === 'cancel'">
        <label class="field-label" for="cancel-reason">취소 사유</label>
        <select id="cancel-reason" v-model="reason" class="field-control">
          <option v-for="[value, label] in reasonOptions" :key="value" :value="value">{{ label }}</option>
        </select>
        <label class="field-label" for="cancel-detail">상세 사유</label>
        <textarea id="cancel-detail" v-model="detail" class="field-control field-control--area" maxlength="500" placeholder="필요하면 사유를 남겨 주세요" />
      </template>

      <p v-if="errorMessage" class="trade-panel__error">{{ errorMessage }}</p>
      <p v-if="doneMessage" class="trade-panel__done">{{ doneMessage }}</p>
    </section>

    <div class="action-bar">
      <button v-if="postId" type="button" class="action-bar__btn action-bar__btn--secondary" @click="router.push({ name: 'post-detail', params: { postId } })">게시글</button>
      <button
        type="button"
        class="action-bar__btn action-bar__btn--primary"
        :disabled="isSubmitting || !!doneMessage"
        @click="mode === 'complete' ? complete() : cancel()"
      >
        {{ isSubmitting ? '처리 중' : mode === 'complete' ? '구매 확정' : '거래 취소' }}
      </button>
    </div>
  </main>
</template>

<style scoped>
.trade-panel { margin: 18px 20px; padding: 20px; border: 1px solid var(--color-line, #e8e0d6); border-radius: 18px; background: var(--color-surface, #fff); }
.trade-panel__eyebrow { color: var(--color-primary, #c98a4b); font-size: 13px; font-weight: 700; }
.trade-panel__title { margin: 8px 0; font-size: 20px; }
.trade-panel__desc, .field-label { color: var(--color-mute, #8a8178); font-size: 13px; line-height: 1.5; }
.segmented { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; padding: 4px; margin: 18px 0; border-radius: 12px; background: var(--color-bg, #faf6f1); }
.segmented button { border: 0; border-radius: 9px; padding: 10px 0; background: transparent; color: var(--color-mute, #8a8178); font-weight: 700; }
.segmented button.active { background: var(--color-surface, #fff); color: var(--color-ink, #3d362e); }
.field-label { display: block; margin: 12px 0 6px; }
.field-control { width: 100%; box-sizing: border-box; border: 1px solid var(--color-line, #e8e0d6); border-radius: 12px; padding: 12px; font: inherit; background: #fff; }
.field-control--area { min-height: 96px; resize: vertical; }
.trade-panel__error { color: #c2542e; font-size: 13px; }
.trade-panel__done { color: var(--color-primary, #c98a4b); font-weight: 700; }
</style>
