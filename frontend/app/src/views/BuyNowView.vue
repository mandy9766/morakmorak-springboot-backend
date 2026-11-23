<!--
  src/views/BuyNowView.vue
  경매 즉시구매 — 보유 포인트 차감/보관 → 거래/채팅 생성.
-->
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useAuction } from '@/composables/useAuction'
import { useWallet } from '@/composables/useWallet'
import { usePost } from '@/composables/usePost'
import type { BuyNowConfirmResult } from '@/types/auction'
import type { PostDetail } from '@/types/post'
import type { WalletBalance } from '@/types/wallet'

const route = useRoute()
const router = useRouter()
const { fetchPostDetail } = usePost()
const { buyNow } = useAuction()
const wallet = useWallet()

const post = ref<PostDetail | null>(null)
const result = ref<BuyNowConfirmResult | null>(null)
const balance = ref<WalletBalance | null>(null)
const loading = ref(true)
const submitting = ref(false)
const error = ref('')

const postId = computed(() => Number(route.params.postId))
const auction = computed(() => post.value?.auction ?? null)
const buyNowPrice = computed(() => auction.value?.buyNowPrice ?? null)
const available = computed(() => balance.value?.available ?? 0)
const lacksBalance = computed(() => !!buyNowPrice.value && available.value < buyNowPrice.value)
const canBuyNow = computed(() =>
  !!auction.value &&
  auction.value.status === 'OPEN' &&
  !!buyNowPrice.value &&
  post.value?.status === 'OPEN' &&
  !lacksBalance.value,
)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [postResult, balanceResult] = await Promise.all([
      fetchPostDetail(postId.value),
      wallet.fetchBalance(),
    ])
    post.value = postResult
    balance.value = balanceResult
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '즉시구매 정보를 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (!auction.value || !buyNowPrice.value || submitting.value) return
  submitting.value = true
  error.value = ''
  try {
    result.value = await buyNow(auction.value.auctionId)
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '즉시구매에 실패했어요.'
    if (e instanceof HttpError && e.code === 'INSUFFICIENT_BALANCE') {
      balance.value = await wallet.fetchBalance()
    }
  } finally {
    submitting.value = false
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
      <div class="topbar__title">즉시구매</div>
      <div class="iconbtn__group" />
    </header>

    <div v-if="loading" class="state">불러오는 중</div>
    <div v-else-if="error && !post" class="state state--error">
      {{ error }}<br />
      <button type="button" @click="load">다시 시도</button>
    </div>

    <template v-else-if="post && auction">
      <section v-if="result" class="done">
        <span class="done__eyebrow">거래가 시작됐어요</span>
        <h1 class="done__title">{{ post.title }}</h1>
        <p class="done__desc">구매 금액은 포인트로 보관됩니다. 상품을 확인한 뒤 구매 확정을 진행해 주세요.</p>
        <div class="done__grid">
          <span>거래 번호</span><strong>{{ result.tradeId }}</strong>
          <span>채팅방</span><strong>{{ result.chatRoomId }}</strong>
        </div>
        <div class="done__actions">
          <button type="button" class="btn btn--secondary" @click="router.replace({ name: 'chat-room', params: { chatRoomId: result.chatRoomId } })">채팅으로</button>
          <button type="button" class="btn btn--primary" @click="router.replace({ name: 'trade-complete', params: { tradeId: result.tradeId }, query: { postId: post.postId } })">거래 확인</button>
        </div>
      </section>

      <template v-else>
        <section class="summary">
          <span class="summary__eyebrow">즉시구매가</span>
          <h1 class="summary__title">{{ post.title }}</h1>
          <strong class="summary__price">{{ (buyNowPrice ?? 0).toLocaleString('ko-KR') }}원</strong>
          <p class="summary__notice">보유 포인트로 즉시구매가 진행되고 거래와 채팅방이 바로 생성됩니다.</p>
          <div class="summary__wallet">
            <span>사용 가능 포인트</span>
            <strong>{{ available.toLocaleString('ko-KR') }}원</strong>
          </div>
          <p v-if="lacksBalance" class="inline-error">포인트가 부족해요. 충전 후 구매할 수 있어요.</p>
        </section>

        <p v-if="error" class="inline-error">{{ error }}</p>
        <div class="action-bar">
          <button type="button" class="action-bar__btn action-bar__btn--secondary" @click="router.back()">취소</button>
          <button v-if="lacksBalance" type="button" class="action-bar__btn action-bar__btn--primary" @click="router.push({ name: 'wallet-charge', query: { amount: buyNowPrice } })">
            충전하기
          </button>
          <button
            v-else
            type="button"
            class="action-bar__btn action-bar__btn--primary"
            :disabled="!canBuyNow || submitting"
            @click="submit"
          >
            {{ submitting ? '구매 중' : '즉시구매 확정' }}
          </button>
        </div>
      </template>
    </template>

    <div v-else class="state">즉시구매할 수 없는 게시글이에요.</div>
  </main>
</template>

<style scoped>
.state { padding: 80px 20px; text-align: center; color: var(--color-mute); }
.summary, .done { margin: 18px 20px; padding: 20px; border: 1px solid var(--color-line, #e8e0d6); border-radius: 18px; background: var(--color-surface, #fff); }
.summary__eyebrow, .done__eyebrow { color: var(--color-primary, #c98a4b); font-size: 13px; font-weight: 700; }
.summary__title, .done__title { margin: 8px 0 14px; font-size: 20px; line-height: 1.35; }
.summary__price { display: block; font-size: 28px; color: var(--color-ink, #3d362e); max-width: 100%; overflow-wrap: anywhere; word-break: break-word; }
.summary__notice, .done__desc, .inline-error { color: var(--color-mute, #8a8178); font-size: 13px; line-height: 1.5; }
.inline-error { margin: 0 20px; color: #c2542e; }
.summary .inline-error { margin: 10px 0 0; }
.summary__wallet { display: flex; justify-content: space-between; gap: 12px; margin-top: 16px; padding-top: 14px; border-top: 1px solid var(--color-line, #e8e0d6); font-size: 14px; }
.summary__wallet span { color: var(--color-mute, #8a8178); }
.summary__wallet strong { color: var(--color-ink, #3d362e); min-width: 0; overflow-wrap: anywhere; word-break: break-word; }
.done__grid { display: grid; grid-template-columns: 1fr auto; gap: 8px; margin-top: 18px; font-size: 14px; }
.done__grid span { color: var(--color-mute, #8a8178); }
.done__actions { display: flex; gap: 10px; margin-top: 20px; }
.btn { flex: 1; border-radius: 12px; border: 1px solid var(--color-line, #e8e0d6); padding: 13px 0; font-weight: 700; }
.btn--primary { background: var(--color-primary, #c98a4b); border-color: var(--color-primary, #c98a4b); color: #fff; }
.btn--secondary { background: var(--color-surface, #fff); color: var(--color-ink, #3d362e); }
</style>
