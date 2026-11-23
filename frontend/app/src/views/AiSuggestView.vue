<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAiSuggestion } from '@/composables/useAiSuggestion'
import { useAiDraftStore, type EditableAiDraft } from '@/stores/aiDraft'
import { HttpError } from '@/types/auth'
import type { AiSuggestionInput } from '@/types/aiSuggestion'

const router = useRouter()
const route = useRoute()
const draftStore = useAiDraftStore()
const { isSuggesting, requestSuggestion } = useAiSuggestion()

const CONDITIONS = ['', '새상품급(S급)', '사용감 적음(A급)', '사용감 보통(B급)', '사용감 많음(C급)']
const CATEGORIES = ['의류', '가전·디지털', '도서·음반', '가구·생활', '유아·아동', '스포츠·취미', '기타']

const input = reactive<Required<AiSuggestionInput>>({
  itemName: draftStore.input.itemName ?? '',
  usedPeriod: draftStore.input.usedPeriod ?? '',
  condition: draftStore.input.condition ?? '',
  defects: draftStore.input.defects ?? '',
  accessories: draftStore.input.accessories ?? '',
  purchasePrice: draftStore.input.purchasePrice ?? '',
  tradeMethod: draftStore.input.tradeMethod ?? '',
  keywords: draftStore.input.keywords ?? '',
})

const preview = reactive({
  title: draftStore.draft?.title ?? '',
  description: draftStore.draft?.description ?? '',
  category: draftStore.draft?.category ?? CATEGORIES[0],
  tradeType: draftStore.draft?.tradeType ?? (draftStore.tradeType === 'donation' ? 'DONATION' : 'AUCTION'),
  suggestedStartPrice: draftStore.draft?.suggestedStartPrice != null ? String(draftStore.draft.suggestedStartPrice) : '',
  suggestedBuyNowPrice: draftStore.draft?.suggestedBuyNowPrice != null ? String(draftStore.draft.suggestedBuyNowPrice) : '',
  generated: draftStore.draft?.generated ?? true,
})

const serverError = computed(() => draftStore.images.length === 0 ? '사진을 1장 이상 등록하면 AI로 소개글을 만들 수 있어요.' : '')
const sourceRouteName = computed(() => draftStore.tradeType === 'donation' ? 'post-write-donation' : 'post-write-auction')
const hasPreview = computed(() => preview.title.trim().length > 0 || preview.description.trim().length > 0)
const canUseDraft = computed(() => preview.title.trim().length > 0 && preview.description.trim().length > 0)
const showPreview = ref(false)
const startRec = computed(() => draftStore.result?.suggestedStartPrice ?? null)
const buyNowRec = computed(() => draftStore.result?.suggestedBuyNowPrice ?? null)
const hasStartRec = computed(() => startRec.value != null)
const hasBuyNowRec = computed(() => buyNowRec.value != null)
const startRecLabel = computed(() => formatWon(startRec.value))
const buyNowRecLabel = computed(() => formatWon(buyNowRec.value))
const showPriceHint = computed(() =>
  draftStore.tradeType === 'auction'
  && !hasStartRec.value
  && !hasBuyNowRec.value,
)

onMounted(() => {
  if (draftStore.images.length === 0) {
    router.replace({ name: route.name === 'post-write-donation-ai' ? 'post-write-donation' : 'post-write-auction' })
  }
})

async function generate() {
  if (draftStore.images.length === 0) return
  draftStore.saveInput({ ...input })
  try {
    const result = await requestSuggestion(draftStore.images, input)
    draftStore.setResult(result)
    preview.title = result.title
    preview.description = result.description
    preview.category = normalizeCategory(result.category)
    preview.tradeType = result.tradeType
    preview.suggestedStartPrice = result.suggestedStartPrice != null ? String(result.suggestedStartPrice) : ''
    preview.suggestedBuyNowPrice = result.suggestedBuyNowPrice != null ? String(result.suggestedBuyNowPrice) : ''
    preview.generated = result.generated
    showPreview.value = true
  } catch (error) {
    window.alert(error instanceof HttpError ? error.message : 'AI 소개글 만들기에 실패했어요.')
  }
}

function useDraft() {
  if (!canUseDraft.value) return
  const nextDraft: EditableAiDraft = {
    title: preview.title.trim(),
    description: preview.description.trim(),
    category: normalizeCategory(preview.category),
    tradeType: preview.tradeType as 'AUCTION' | 'DONATION',
    suggestedStartPrice: numberOrNull(preview.suggestedStartPrice),
    suggestedBuyNowPrice: numberOrNull(preview.suggestedBuyNowPrice),
    generated: preview.generated,
  }
  draftStore.setDraft(nextDraft)
  returnToWrite()
}

function goBack() {
  returnToWrite()
}

function returnToWrite() {
  if (window.history.length > 1) {
    router.back()
    return
  }
  router.replace({ name: sourceRouteName.value })
}

function discardPreview() {
  showPreview.value = false
  preview.title = ''
  preview.description = ''
  preview.category = CATEGORIES[0]
  preview.tradeType = draftStore.tradeType === 'donation' ? 'DONATION' : 'AUCTION'
  preview.suggestedStartPrice = ''
  preview.suggestedBuyNowPrice = ''
  preview.generated = true
  draftStore.clearResult()
}

function normalizeCategory(category: string): string {
  if (CATEGORIES.includes(category)) return category
  if (category.includes('전자') || category.includes('디지털')) return '가전·디지털'
  if (category.includes('가구') || category.includes('생활')) return '가구·생활'
  if (category.includes('도서') || category.includes('음반')) return '도서·음반'
  if (category.includes('유아') || category.includes('아동')) return '유아·아동'
  if (category.includes('스포츠') || category.includes('취미')) return '스포츠·취미'
  return '기타'
}

function numberOrNull(value: string): number | null {
  const normalized = value.trim().replaceAll(',', '')
  if (!normalized) return null
  const parsed = Number(normalized)
  return Number.isFinite(parsed) && parsed >= 0 ? parsed : null
}

function formatWon(value: number | null): string {
  return value != null ? `${value.toLocaleString('ko-KR')}원` : ''
}
</script>

<template>
  <main class="shell shell--write ai-suggest">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="goBack">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">AI 소개글 만들기</div>
      <span />
    </header>

    <section class="ai-suggest__summary">
      <strong>{{ draftStore.images.length }}장</strong>
      <span>{{ draftStore.tradeType === 'donation' ? '나눔글' : '경매글' }} 초안을 만들어요</span>
    </section>

    <section class="form-section">
      <div class="form-section__head">
        <div class="form-section__title">상품 정보</div>
        <div class="ai-suggest__info-hint">정보를 많이 줄수록 AI가 더 잘 작성해줘요</div>
      </div>
      <div class="field">
        <label class="field__label ai-suggest__label" for="ai-item-name">
          상품명
        </label>
        <input id="ai-item-name" v-model="input.itemName" class="field__input" maxlength="100" placeholder="예: 노트북, 아이패드, 애플펜슬" />
      </div>
      <div class="field">
        <label class="field__label" for="ai-used-period">사용 기간 / 구매 시기</label>
        <input id="ai-used-period" v-model="input.usedPeriod" class="field__input" maxlength="100" placeholder="예: 3개월 사용, 2025년 12월 구매" />
      </div>
      <div class="field">
        <label class="field__label" for="ai-condition">상태 등급</label>
        <select id="ai-condition" v-model="input.condition" class="field__select">
          <option v-for="condition in CONDITIONS" :key="condition" :value="condition">
            {{ condition || '미선택' }}
          </option>
        </select>
      </div>
      <div class="field">
        <label class="field__label" for="ai-defects">하자 여부 / 상세</label>
        <textarea id="ai-defects" v-model="input.defects" class="field__textarea ai-suggest__small-textarea" maxlength="300" placeholder="예: 우측 하단 미세 기스, 기능 이상 없음" />
      </div>
      <div class="field">
        <label class="field__label" for="ai-accessories">구성품</label>
        <textarea id="ai-accessories" v-model="input.accessories" class="field__textarea ai-suggest__small-textarea" maxlength="300" placeholder="예: 박스, 충전기 포함 / 설명서 분실" />
      </div>
      <div class="field">
        <label class="field__label" for="ai-purchase-price">구매한 가격</label>
        <input id="ai-purchase-price" v-model="input.purchasePrice" class="field__input" maxlength="30" inputmode="numeric" placeholder="예: 329,000원" />
      </div>
      <div class="field">
        <label class="field__label" for="ai-trade-method">거래 방식 / 지역</label>
        <input id="ai-trade-method" v-model="input.tradeMethod" class="field__input" maxlength="150" placeholder="예: 강남역 직거래, 반값택배 가능" />
      </div>
      <div class="field">
        <label class="field__label" for="ai-keywords">추가 메모</label>
        <textarea id="ai-keywords" v-model="input.keywords" class="field__textarea ai-suggest__small-textarea" maxlength="200" placeholder="판매 사유나 강조할 내용을 적어 주세요" />
      </div>
      <p v-if="serverError" class="field__error">{{ serverError }}</p>
      <button type="button" class="ai-suggest__generate" :disabled="draftStore.images.length === 0 || isSuggesting" @click="generate">
        {{ isSuggesting ? '작성 중' : '작성' }}
      </button>
    </section>

    <Transition name="ai-modal">
      <div v-if="showPreview && hasPreview" class="ai-modal" @click.self="discardPreview">
        <section class="ai-modal__panel" role="dialog" aria-modal="true" aria-labelledby="ai-preview-heading">
          <div class="form-section__head">
            <div id="ai-preview-heading" class="form-section__title">미리보기</div>
            <div v-if="!preview.generated" class="ai-suggest__demo">데모 추정</div>
          </div>
          <div class="field">
            <label class="field__label" for="ai-preview-title">제목</label>
            <input id="ai-preview-title" v-model="preview.title" class="field__input" maxlength="100" />
          </div>
          <div class="field">
            <label class="field__label" for="ai-preview-description">설명</label>
            <textarea id="ai-preview-description" v-model="preview.description" class="field__textarea ai-suggest__preview-textarea" />
          </div>
          <div class="field">
            <label class="field__label" for="ai-preview-category">카테고리</label>
            <select id="ai-preview-category" v-model="preview.category" class="field__select">
              <option v-for="category in CATEGORIES" :key="category" :value="category">{{ category }}</option>
            </select>
          </div>
          <div v-if="draftStore.tradeType === 'auction'" class="ai-suggest__price-grid">
            <div class="field">
              <label class="field__label" for="ai-preview-start">시작가</label>
              <input id="ai-preview-start" v-model="preview.suggestedStartPrice" class="field__input" inputmode="numeric" placeholder="직접 입력" />
              <p v-if="hasStartRec" class="ai-modal__price-rec">
                추천 시작가 : {{ startRecLabel }}
              </p>
            </div>
            <div class="field">
              <label class="field__label" for="ai-preview-buy-now">즉시구매가</label>
              <input id="ai-preview-buy-now" v-model="preview.suggestedBuyNowPrice" class="field__input" inputmode="numeric" placeholder="직접 입력" />
              <p v-if="hasBuyNowRec" class="ai-modal__price-rec">
                추천 즉시구매가 : {{ buyNowRecLabel }}
              </p>
            </div>
          </div>
          <p v-if="showPriceHint" class="ai-modal__price-hint">
            추천 가격을 제공하기에 정보가 부족해요. 직접 입력해 주세요.
          </p>
          <div class="ai-modal__actions">
            <button type="button" class="ai-modal__cancel" @click="discardPreview">취소</button>
            <button type="button" class="ai-modal__confirm" :disabled="!canUseDraft" @click="useDraft">
              이 내용으로 작성
            </button>
          </div>
        </section>
      </div>
    </Transition>
  </main>
</template>

<style scoped>
.ai-suggest__summary {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 14px 20px;
  background: var(--color-canvas-soft);
  color: var(--color-body);
  font-size: 13px;
}
.ai-suggest__summary strong {
  color: var(--color-ink);
  font-weight: 800;
}
.ai-suggest__label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.ai-suggest__info-hint {
  color: var(--color-success, #15803d);
  font-size: 12px;
  font-weight: 800;
}
.ai-suggest .form-section > .field:first-of-type {
  margin-top: 18px;
}
.ai-suggest__small-textarea {
  min-height: 92px;
}
.ai-suggest__preview-textarea {
  min-height: 240px;
  white-space: pre-line;
}
.ai-suggest__generate {
  width: 100%;
  min-height: 46px;
  margin-top: 16px;
  border: 0;
  border-radius: 14px;
  background: var(--color-primary);
  color: var(--color-on-primary);
  font-family: var(--font-body);
  font-size: 15px;
  font-weight: 800;
  cursor: pointer;
}
.ai-suggest__generate:disabled {
  background: var(--color-canvas-soft);
  color: var(--color-mute);
  cursor: not-allowed;
}
.ai-suggest__demo {
  padding: 4px 9px;
  border-radius: 9999px;
  background: var(--color-canvas-soft);
  color: var(--color-ink);
  font-size: 12px;
  font-weight: 800;
}
.ai-suggest__price-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.ai-suggest__price-grid .field {
  margin-top: 14px;
}
.ai-modal {
  position: fixed;
  inset: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background: rgba(0, 0, 0, 0.45);
}
.ai-modal__panel {
  width: 100%;
  max-width: 420px;
  max-height: 86vh;
  overflow-y: auto;
  border-radius: 18px;
  background: var(--color-canvas);
  padding: 20px;
  box-shadow: 0 20px 48px rgba(0, 0, 0, 0.18);
}
.ai-modal__price-hint {
  margin: 8px 0 0;
  color: var(--color-danger, #d92d20);
  font-size: 13px;
  font-weight: 800;
}
.ai-modal__price-rec {
  margin: 6px 0 0;
  color: var(--color-mute);
  font-size: 12px;
  font-weight: 700;
}
.ai-modal__actions {
  display: grid;
  grid-template-columns: 1fr 1.4fr;
  gap: 10px;
  margin-top: 20px;
}
.ai-modal__cancel,
.ai-modal__confirm {
  min-height: 48px;
  border: 0;
  border-radius: 14px;
  font-family: var(--font-body);
  font-size: 15px;
  font-weight: 800;
  cursor: pointer;
}
.ai-modal__cancel {
  background: var(--color-canvas-soft);
  color: var(--color-body);
}
.ai-modal__confirm {
  background: var(--color-primary);
  color: var(--color-on-primary);
}
.ai-modal__confirm:disabled {
  background: var(--color-canvas-soft);
  color: var(--color-mute);
  cursor: not-allowed;
}
.ai-modal-enter-active,
.ai-modal-leave-active {
  transition: opacity 0.22s ease;
}
.ai-modal-enter-from,
.ai-modal-leave-to {
  opacity: 0;
}
.ai-modal-enter-active .ai-modal__panel,
.ai-modal-leave-active .ai-modal__panel {
  transition: transform 0.22s ease;
}
.ai-modal-enter-from .ai-modal__panel,
.ai-modal-leave-to .ai-modal__panel {
  transform: translateY(12px) scale(0.98);
}
@media (max-width: 420px) {
  .ai-suggest__price-grid {
    grid-template-columns: 1fr;
    gap: 0;
  }
  .ai-modal {
    align-items: flex-end;
    padding: 16px;
  }
  .ai-modal__panel {
    max-height: 90vh;
    border-radius: 18px 18px 12px 12px;
  }
}
</style>
