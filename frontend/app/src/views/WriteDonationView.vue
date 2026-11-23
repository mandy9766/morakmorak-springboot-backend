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
const activeAiDraft = computed(() => aiDraftStore.tradeType === 'donation' ? aiDraftStore.draft : null)
const uploader = useImageUpload(aiDraftStore.tradeType === 'donation' ? aiDraftStore.images : [])

const CATEGORIES = ['의류', '가전·디지털', '도서·음반', '가구·생활', '유아·아동', '스포츠·취미', '기타']

const form = reactive({
  title: activeAiDraft.value?.title ?? '',
  content: activeAiDraft.value?.description ?? '',
  category: activeAiDraft.value?.category ?? CATEGORIES[0],
  location: SEOUL_DISTRICTS[0],
})
const submitting = ref(false)
const serverError = ref('')
const fileInput = ref<HTMLInputElement | null>(null)

const titleCount = computed(() => form.title.trim().length)
const canSubmit = computed(() =>
  titleCount.value > 0 &&
  titleCount.value <= 100 &&
  form.content.trim().length > 0 &&
  uploader.items.value.length > 0 &&
  !submitting.value,
)
const canSuggest = computed(() => uploader.items.value.length > 0)

function onFilesSelected(event: Event) {
  const input = event.target as HTMLInputElement
  if (input.files) uploader.addFiles(input.files)
  input.value = ''
}

function startAiDraft() {
  serverError.value = ''
  if (uploader.files.value.length === 0) {
    serverError.value = '사진을 1장 이상 등록하면 AI로 소개글을 만들 수 있어요.'
    return
  }
  aiDraftStore.start('donation', uploader.files.value)
  router.push({ name: 'post-write-donation-ai' })
}

async function submit() {
  serverError.value = ''
  if (!canSubmit.value) {
    serverError.value = uploader.items.value.length === 0
      ? '이미지를 최소 1장 첨부해 주세요.'
      : '필수 입력값을 확인해 주세요.'
    return
  }
  submitting.value = true
  try {
    const payload: CreatePostPayload = {
      title: form.title.trim(),
      content: form.content.trim(),
      tradeType: 'DONATION',
      category: form.category,
      location: form.location,
    }
    const created = await createPost(payload, uploader.files.value)
    aiDraftStore.clear()
    router.replace({ name: 'post-detail', params: { postId: String(created.postId) } })
  } catch (e) {
    serverError.value = e instanceof HttpError ? e.message : '나눔글을 등록하지 못했어요.'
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
      <div class="topbar__title">나눔 글쓰기</div>
      <span />
    </header>

    <form class="form" @submit.prevent="submit">
      <section class="form-section">
        <div class="form-section__head">
          <div class="form-section__title form-section__title-required">사진</div>
          <div class="form-section__hint">최대 10장</div>
        </div>
        <div class="imgpicker">
          <button
            type="button"
            class="imgpicker__add"
            :class="{ 'imgpicker__add--disabled': !uploader.canAddMore.value }"
            @click="fileInput?.click()"
          >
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
          <label class="field__label" for="donation-title">제목</label>
          <input id="donation-title" v-model="form.title" class="field__input" maxlength="100" placeholder="제목을 입력해 주세요" />
          <div class="field__counter">{{ titleCount }}/100</div>
        </div>
        <div class="field">
          <label class="field__label" for="donation-content">설명</label>
          <textarea id="donation-content" v-model="form.content" class="field__textarea" placeholder="상태, 사용감, 전달 방법을 적어 주세요" />
        </div>
      </section>

      <section class="form-section">
        <div class="field">
          <label class="field__label" for="donation-category">카테고리</label>
          <select id="donation-category" v-model="form.category" class="field__select">
            <option v-for="category in CATEGORIES" :key="category" :value="category">{{ category }}</option>
          </select>
        </div>
        <div class="field">
          <label class="field__label" for="donation-location">지역</label>
          <select id="donation-location" v-model="form.location" class="field__select">
            <option v-for="region in SEOUL_DISTRICTS" :key="region" :value="region">{{ region }}</option>
          </select>
        </div>
      </section>

      <p v-if="serverError" class="write-error">{{ serverError }}</p>

      <div class="submit-bar">
        <button type="button" class="submit-bar__draft" @click="router.back()">취소</button>
        <button type="submit" class="submit-bar__main" :disabled="!canSubmit">
          {{ submitting ? '등록 중' : '나눔 등록' }}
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
.ai-helper__button {
  margin-top: 14px;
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
