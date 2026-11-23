<!--
  src/components/auction/BidModal.vue
  입찰 모달 — 금액 입력(현재가+입찰단위 이상, 단위 배수) → 포인트 hold → 입찰 확정.
-->
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useAuction } from '@/composables/useAuction'
import { useWallet } from '@/composables/useWallet'
import type { BidConfirmResult } from '@/types/auction'
import type { PostAuction } from '@/types/post'
import type { WalletBalance } from '@/types/wallet'

const props = defineProps<{
  auction: PostAuction
}>()

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'confirmed', result: BidConfirmResult): void
}>()

const router = useRouter()
const { placeBid } = useAuction()
const wallet = useWallet()

const minBid = computed(() => props.auction.currentPrice + props.auction.bidUnit)
const bidPrice = ref<number>(minBid.value)
const balance = ref<WalletBalance | null>(null)
const submitting = ref(false)
const error = ref('')
const balanceLoading = ref(false)

const available = computed(() => balance.value?.available ?? 0)
const lacksBalance = computed(() => !balance.value || available.value < (bidPrice.value || 0))

const invalidReason = computed(() => {
  if (!bidPrice.value || bidPrice.value < minBid.value) {
    return `최소 ${minBid.value.toLocaleString('ko-KR')}원 이상 입력하세요.`
  }
  if (bidPrice.value % props.auction.bidUnit !== 0) {
    return `${props.auction.bidUnit.toLocaleString('ko-KR')}원 단위로 입력하세요.`
  }
  return ''
})

function addUnit(times: number) {
  bidPrice.value = (bidPrice.value || props.auction.currentPrice) + props.auction.bidUnit * times
}

async function loadBalance() {
  balanceLoading.value = true
  try {
    balance.value = await wallet.fetchBalance()
  } catch {
    balance.value = null
  } finally {
    balanceLoading.value = false
  }
}

async function submit() {
  if (invalidReason.value || submitting.value) return
  if (lacksBalance.value) {
    router.push({ name: 'wallet-charge', query: { amount: bidPrice.value } })
    return
  }
  submitting.value = true
  error.value = ''
  try {
    const result = await placeBid(props.auction.auctionId, bidPrice.value)
    emit('confirmed', result)
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '입찰에 실패했어요.'
    if (e instanceof HttpError && e.code === 'INSUFFICIENT_BALANCE') {
      await loadBalance()
    }
  } finally {
    submitting.value = false
  }
}

onMounted(loadBalance)
</script>

<template>
  <div class="modal-backdrop" @click.self="emit('close')">
    <div class="modal" role="dialog" aria-modal="true" aria-label="입찰하기">
      <h2 class="modal__title">입찰하기</h2>
      <div class="modal__row">
        <span>현재가</span>
        <strong>{{ auction.currentPrice.toLocaleString('ko-KR') }}원</strong>
      </div>
      <div class="modal__row">
        <span>입찰 단위</span>
        <span>+{{ auction.bidUnit.toLocaleString('ko-KR') }}원</span>
      </div>
      <div class="modal__row">
        <span>사용 가능 포인트</span>
        <strong>{{ balanceLoading ? '확인 중' : available.toLocaleString('ko-KR') + '원' }}</strong>
      </div>

      <label class="modal__label" for="bid-price">입찰 금액</label>
      <input
        id="bid-price"
        v-model.number="bidPrice"
        type="number"
        class="modal__input"
        :min="minBid"
        :step="auction.bidUnit"
      />
      <div class="modal__quick">
        <button type="button" @click="addUnit(1)">+{{ auction.bidUnit.toLocaleString('ko-KR') }}</button>
        <button type="button" @click="addUnit(5)">+{{ (auction.bidUnit * 5).toLocaleString('ko-KR') }}</button>
        <button type="button" @click="addUnit(10)">+{{ (auction.bidUnit * 10).toLocaleString('ko-KR') }}</button>
      </div>

      <p v-if="invalidReason" class="modal__hint">{{ invalidReason }}</p>
      <p v-else-if="lacksBalance" class="modal__hint">포인트가 부족해요. 충전 후 입찰할 수 있어요.</p>
      <p v-if="error" class="modal__error">{{ error }}</p>
      <p class="modal__notice">입찰 금액은 보유 포인트에서 보관되고, 상위 입찰 시 즉시 사용 가능 포인트로 돌아옵니다.</p>

      <div class="modal__actions">
        <button type="button" class="modal__btn" @click="emit('close')">닫기</button>
        <button
          type="button"
          class="modal__btn modal__btn--primary"
          :disabled="!!invalidReason || submitting"
          @click="submit"
        >
          {{ submitting ? '입찰 중' : lacksBalance ? '충전하러 가기' : `${(bidPrice || 0).toLocaleString('ko-KR')}원 입찰` }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(40, 32, 24, 0.45);
  display: flex;
  align-items: flex-end;
  justify-content: center;
  z-index: 60;
}

.modal {
  width: min(480px, 100%);
  background: var(--color-surface, #fff);
  border-radius: 20px 20px 0 0;
  padding: 22px 20px 26px;
}

.modal__title {
  margin: 0 0 14px;
  font-size: 17px;
}

.modal__row {
  display: flex;
  justify-content: space-between;
  font-size: 14px;
  padding: 4px 0;
  color: var(--color-ink, #3d362e);
}

.modal__label {
  display: block;
  margin: 14px 0 6px;
  font-size: 13px;
  color: var(--color-mute, #8a8178);
}

.modal__input {
  width: 100%;
  box-sizing: border-box;
  border: 1px solid var(--color-line, #e8e0d6);
  border-radius: 12px;
  padding: 12px 14px;
  font-size: 16px;
}

.modal__quick {
  display: flex;
  gap: 8px;
  margin-top: 8px;
}

.modal__quick button {
  border: 1px solid var(--color-line, #e8e0d6);
  background: var(--color-bg, #faf6f1);
  border-radius: 999px;
  padding: 6px 12px;
  font-size: 12px;
  cursor: pointer;
}

.modal__hint {
  color: #c2542e;
  font-size: 12px;
  margin: 8px 0 0;
}

.modal__error {
  color: #c2542e;
  font-size: 13px;
  margin: 8px 0 0;
}

.modal__notice {
  color: var(--color-mute, #8a8178);
  font-size: 12px;
  margin: 10px 0 0;
}

.modal__actions {
  display: flex;
  gap: 10px;
  margin-top: 18px;
}

.modal__btn {
  flex: 1;
  border: 1px solid var(--color-line, #e8e0d6);
  background: var(--color-surface, #fff);
  border-radius: 12px;
  padding: 13px 0;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
}

.modal__btn--primary {
  background: var(--color-primary, #c98a4b);
  border-color: var(--color-primary, #c98a4b);
  color: #fff;
}

.modal__btn:disabled {
  opacity: 0.5;
  cursor: default;
}
</style>
