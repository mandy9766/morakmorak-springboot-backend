<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useImageUpload } from '@/composables/useImageUpload'
import { usePost } from '@/composables/usePost'
import { useAiDraftStore } from '@/stores/aiDraft'
import { SEOUL_DISTRICTS } from '@/constants/regions'
import type { CreatePostPayload } from '@/types/post'

const router = useRouter()
const { createPost } = usePost()
const aiDraftStore = useAiDraftStore()
const activeAiDraft = computed(() => aiDraftStore.tradeType === 'auction' ? aiDraftStore.draft : null)
const uploader = useImageUpload(aiDraftStore.tradeType === 'auction' ? aiDraftStore.images : [])

const CATEGORIES = ['의류', '가전·디지털', '도서·음반', '가구·생활', '유아·아동', '스포츠·취미', '기타']
const DURATIONS = [
  { hours: 24, title: '1일', label: '빠른 마감' },
  { hours: 72, title: '3일', label: '기본' },
  { hours: 168, title: '7일', label: '여유 있게' },
]

const form = reactive({
  title: activeAiDraft.value?.title ?? '',
  content: activeAiDraft.value?.description ?? '',
  category: activeAiDraft.value?.category ?? CATEGORIES[0],
  location: SEOUL_DISTRICTS[0],
  startPrice: activeAiDraft.value?.suggestedStartPrice != null ? String(activeAiDraft.value.suggestedStartPrice) : '',
  buyNowPrice: activeAiDraft.value?.suggestedBuyNowPrice != null ? String(activeAiDraft.value.suggestedBuyNowPrice) : '',
  durationHours: 72,
})
const submitting = ref(false)
const serverError = ref('')
const fileInput = ref<HTMLInputElement | null>(null)

const titleCount = computed(() => form.title.trim().length)
const startPriceNumber = computed(() => Number(form.startPrice))
const buyNowPriceNumber = computed(() => form.buyNowPrice.trim() ? Number(form.buyNowPrice) : null)
const priceError = computed(() => {
  if (!Number.isFinite(startPriceNumber.value) || startPriceNumber.value <= 0) return '시작가는 100원 이상이어야 해요.'
  if (startPriceNumber.value % 100 !== 0) return '시작가는 100원 단위로 입력해 주세요.'
  if (buyNowPriceNumber.value != null) {
    if (buyNowPriceNumber.value % 100 !== 0) return '즉시구매가는 100원 단위로 입력해 주세요.'
    if (buyNowPriceNumber.value < startPriceNumber.value) return '즉시구매가는 시작가보다 작을 수 없어요.'
  }
  return ''
})
const canSubmit = computed(() =>
  titleCount.value > 0 &&
  titleCount.value <= 100 &&
  form.content.trim().length > 0 &&
  uploader.items.value.length > 0 &&
  !priceError.value &&
  !submitting.value,
)
const canSuggest = computed(() => uploader.items.value.length > 0)

function onFilesSelected(event: Event) {
  const input = event.target as HTMLInputElement
  if (input.files) uploader.addFiles(input.files)
  input.value = ''
}

function endAtFromDuration(hours: number): string {
  return new Date(Date.now() + hours * 60 * 60 * 1000).toISOString()
}

function startAiDraft() {
  serverError.value = ''
  if (uploader.files.value.length === 0) {
    serverError.value = '사진을 1장 이상 등록하면 AI로 소개글을 만들 수 있어요.'
    return
  }
  aiDraftStore.start('auction', uploader.files.value)
  router.push({ name: 'post-write-auction-ai' })
}

async function submit() {
  serverError.value = ''
  if (!canSubmit.value) {
    serverError.value = uploader.items.value.length === 0
      ? '이미지를 최소 1장 첨부해 주세요.'
      : priceError.value || '필수 입력값을 확인해 주세요.'
    return
  }
  submitting.value = true
  try {
    const payload: CreatePostPayload = {
      title: form.title.trim(),
      content: form.content.trim(),
      tradeType: 'AUCTION',
      category: form.category,
      location: form.location,
      startPrice: startPriceNumber.value,
      buyNowPrice: buyNowPriceNumber.value,
      endAt: endAtFromDuration(form.durationHours),
    }
    const created = await createPost(payload, uploader.files.value)
    aiDraftStore.clear()
    router.replace({ name: 'post-detail', params: { postId: String(created.postId) } })
  } catch (e) {
    serverError.value = e instanceof HttpError ? e.message : '경매글을 등록하지 못했어요.'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="shell shell--write">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">경매 글쓰기</div>
      <span />
    </header>

    <form class="form" @submit.prevent="submit">
      <section class="form-section">
        <div class="form-section__head">
          <div class="form-section__title form-section__title-required">사진</div>
          <div class="form-section__hint">최대 10장</div>
        </div>
        <div class="imgpicker">
          <button type="button" class="imgpicker__add" :class="{ 'imgpicker__add--disabled': !uploader.canAddMore.value }" @click="fileInput?.click()">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M12 5v14M5 12h14" />
            </svg>
            <span class="imgpicker__count"><strong>{{ uploader.items.value.length }}</strong>/10</span>
          </button>
          <div v-for="(item, index) in uploader.items.value" :key="item.id" class="imgpicker__tile">
            <img :src="item.previewUrl" :alt="item.file.name" />
            <span v-if="index === 0" class="imgpicker__cover">대표</span>
            <button type="button" class="imgpicker__del" aria-label="이미지 삭제" @click="uploader.removeImage(item.id)">×</button>
          </div>
        </div>
        <input ref="fileInput" type="file" accept="image/png,image/jpeg,image/webp" multiple hidden @change="onFilesSelected" />
        <p v-if="uploader.error.value" class="field__error">{{ uploader.error.value }}</p>
      </section>

      <section class="form-section ai-helper">
        <button type="button" class="ai-helper__button" :disabled="!canSuggest" @click="startAiDraft">
          AI로 소개글 만들기
        </button>
        <p v-if="!canSuggest" class="ai-helper__notice">사진을 1장 이상 등록하면 AI로 소개글을 만들 수 있어요.</p>
      </section>

      <section class="form-section">
        <div class="field">
          <label class="field__label" for="auction-title">제목</label>
          <input id="auction-title" v-model="form.title" class="field__input" maxlength="100" placeholder="제목을 입력해 주세요" />
          <div class="field__counter">{{ titleCount }}/100</div>
        </div>
        <div class="field">
          <label class="field__label" for="auction-content">설명</label>
          <textarea id="auction-content" v-model="form.content" class="field__textarea" placeholder="상태, 구성품, 거래 희망 방식을 적어 주세요" />
        </div>
      </section>

      <section class="form-section">
        <div class="field">
          <label class="field__label" for="auction-start">시작가</label>
          <div class="field__inputwrap">
            <input id="auction-start" v-model="form.startPrice" class="field__input" inputmode="numeric" placeholder="1000" />
            <span class="field__suffix">원</span>
          </div>
        </div>
        <div class="field">
          <label class="field__label" for="auction-buy-now">즉시구매가</label>
          <div class="field__inputwrap">
            <input id="auction-buy-now" v-model="form.buyNowPrice" class="field__input" inputmode="numeric" placeholder="선택 입력" />
            <span class="field__suffix">원</span>
          </div>
          <p v-if="priceError" class="field__error">{{ priceError }}</p>
        </div>
        <div class="field">
          <span class="field__label">마감 시간</span>
          <div class="duration-grid">
            <button
              v-for="duration in DURATIONS"
              :key="duration.hours"
              type="button"
              class="duration-tile"
              :class="{ 'duration-tile--active': form.durationHours === duration.hours }"
              @click="form.durationHours = duration.hours"
            >
              <span class="duration-tile__value">{{ duration.title }}</span>
              <span class="duration-tile__label">{{ duration.label }}</span>
            </button>
          </div>
        </div>
      </section>

      <section class="form-section">
        <div class="field">
          <label class="field__label" for="auction-category">카테고리</label>
          <select id="auction-category" v-model="form.category" class="field__select">
            <option v-for="category in CATEGORIES" :key="category" :value="category">{{ category }}</option>
          </select>
        </div>
        <div class="field">
          <label class="field__label" for="auction-location">지역</label>
          <select id="auction-location" v-model="form.location" class="field__select">
            <option v-for="region in SEOUL_DISTRICTS" :key="region" :value="region">{{ region }}</option>
          </select>
        </div>
      </section>

      <p v-if="serverError" class="write-error">{{ serverError }}</p>

      <div class="submit-bar">
        <button type="button" class="submit-bar__draft" @click="router.back()">취소</button>
        <button type="submit" class="submit-bar__main" :disabled="!canSubmit">
          {{ submitting ? '등록 중' : '경매 등록' }}
        </button>
      </div>
    </form>
  </main>
</template>

<style scoped>
.imgpicker__tile img { width: 100%; height: 100%; object-fit: cover; display: block; }
.write-error {
  margin: 12px 20px 0;
  color: var(--color-negative-darkest);
  font-size: 13px;
}
.ai-helper {
  padding-top: 8px;
}
.ai-helper__button {
  margin-top: 0;
  width: 100%;
  border: 0;
  border-radius: 8px;
  padding: 13px 14px;
  background: var(--color-primary);
  color: white;
  font-weight: 700;
}
.ai-helper__button:disabled {
  opacity: 0.5;
}
.ai-helper__notice {
  margin: 8px 0 0;
  color: var(--color-ink);
  font-size: 13px;
  font-weight: 600;
}
</style>
