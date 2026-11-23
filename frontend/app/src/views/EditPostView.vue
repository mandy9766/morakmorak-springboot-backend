<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useImageUpload } from '@/composables/useImageUpload'
import { usePost } from '@/composables/usePost'
import { SEOUL_DISTRICTS } from '@/constants/regions'
import type { PostDetail, PostImage, UpdatePostPayload } from '@/types/post'
import { mediaUrl } from '@/utils/media'

const route = useRoute()
const router = useRouter()
const { fetchPostDetail, updatePost } = usePost()
const uploader = useImageUpload()

const CATEGORIES = ['의류', '가전·디지털', '도서·음반', '가구·생활', '유아·아동', '스포츠·취미', '기타']

const post = ref<PostDetail | null>(null)
const existingImages = ref<PostImage[]>([])
const form = reactive<{
  title: string
  content: string
  category: string
  location: string
}>({
  title: '',
  content: '',
  category: CATEGORIES[0],
  location: SEOUL_DISTRICTS[0],
})
const loading = ref(true)
const submitting = ref(false)
const error = ref('')
const fileInput = ref<HTMLInputElement | null>(null)

const postId = computed(() => Number(route.params.postId))
const titleCount = computed(() => form.title.trim().length)
const totalImageCount = computed(() => existingImages.value.length + uploader.items.value.length)
const canSubmit = computed(() =>
  titleCount.value > 0 &&
  titleCount.value <= 100 &&
  form.content.trim().length > 0 &&
  totalImageCount.value > 0 &&
  totalImageCount.value <= 10 &&
  !submitting.value,
)

function hydrate(detail: PostDetail) {
  post.value = detail
  existingImages.value = [...detail.images].sort((a, b) => a.sortOrder - b.sortOrder)
  form.title = detail.title
  form.content = detail.content
  form.category = detail.category || CATEGORIES[0]
  form.location = detail.region && SEOUL_DISTRICTS.includes(detail.region as typeof SEOUL_DISTRICTS[number])
    ? detail.region
    : SEOUL_DISTRICTS[0]
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    hydrate(await fetchPostDetail(postId.value))
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '게시글을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

function removeExistingImage(imageId: number) {
  existingImages.value = existingImages.value.filter((image) => image.imageId !== imageId)
}

function onFilesSelected(event: Event) {
  const input = event.target as HTMLInputElement
  if (input.files) uploader.addFiles(input.files, existingImages.value.length)
  input.value = ''
}

async function submit() {
  error.value = ''
  if (!canSubmit.value) {
    error.value = totalImageCount.value === 0 ? '이미지를 최소 1장 남겨 주세요.' : '필수 입력값을 확인해 주세요.'
    return
  }
  submitting.value = true
  try {
    const payload: UpdatePostPayload = {
      title: form.title.trim(),
      content: form.content.trim(),
      category: form.category,
      location: form.location,
      keepImageIds: existingImages.value.map((image) => image.imageId),
    }
    const updated = await updatePost(postId.value, payload, uploader.files.value)
    router.replace({ name: 'post-detail', params: { postId: String(updated.postId) } })
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '게시글을 수정하지 못했어요.'
  } finally {
    submitting.value = false
  }
}

onMounted(load)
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
      <div class="topbar__title">게시글 수정</div>
      <span />
    </header>

    <template v-if="loading">
      <div class="edit-loading">불러오는 중</div>
    </template>
    <template v-else>
      <div class="edit-banner">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <circle cx="12" cy="12" r="10" /><path d="M12 8v4" /><path d="M12 16h.01" />
        </svg>
        <span><strong>거래가능</strong> 상태의 글만 수정할 수 있어요.</span>
      </div>

      <form class="form" @submit.prevent="submit">
        <section class="form-section">
          <div class="form-section__head">
            <div class="form-section__title form-section__title-required">사진</div>
            <div class="form-section__hint">{{ totalImageCount }}/10</div>
          </div>
          <div class="imgpicker">
            <button type="button" class="imgpicker__add" :class="{ 'imgpicker__add--disabled': totalImageCount >= 10 }" @click="fileInput?.click()">
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                   stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M12 5v14M5 12h14" />
              </svg>
              <span class="imgpicker__count"><strong>{{ totalImageCount }}</strong>/10</span>
            </button>
            <div v-for="(image, index) in existingImages" :key="image.imageId" class="imgpicker__tile">
              <img :src="mediaUrl(image.imageUrl)" :alt="image.originalFileName" />
              <span v-if="index === 0" class="imgpicker__cover">대표</span>
              <button type="button" class="imgpicker__del" aria-label="이미지 삭제" @click="removeExistingImage(image.imageId)">×</button>
            </div>
            <div v-for="item in uploader.items.value" :key="item.id" class="imgpicker__tile">
              <img :src="item.previewUrl" :alt="item.file.name" />
              <button type="button" class="imgpicker__del" aria-label="이미지 삭제" @click="uploader.removeImage(item.id)">×</button>
            </div>
          </div>
          <input ref="fileInput" type="file" accept="image/png,image/jpeg,image/webp" multiple hidden @change="onFilesSelected" />
          <p v-if="uploader.error.value" class="field__error">{{ uploader.error.value }}</p>
        </section>

        <section class="form-section">
          <div class="field">
            <label class="field__label" for="edit-title">제목</label>
            <input id="edit-title" v-model="form.title" class="field__input" maxlength="100" />
            <div class="field__counter">{{ titleCount }}/100</div>
          </div>
          <div class="field">
            <label class="field__label" for="edit-content">설명</label>
            <textarea id="edit-content" v-model="form.content" class="field__textarea" />
          </div>
        </section>

        <section class="form-section">
          <div class="field">
            <label class="field__label" for="edit-category">카테고리</label>
            <select id="edit-category" v-model="form.category" class="field__select">
              <option v-for="category in CATEGORIES" :key="category" :value="category">{{ category }}</option>
            </select>
          </div>
          <div class="field">
            <label class="field__label" for="edit-location">지역</label>
            <select id="edit-location" v-model="form.location" class="field__select">
              <option v-for="region in SEOUL_DISTRICTS" :key="region" :value="region">{{ region }}</option>
            </select>
          </div>
        </section>

        <p v-if="error" class="write-error">{{ error }}</p>

        <div class="submit-bar">
          <button type="button" class="submit-bar__draft" @click="router.back()">취소</button>
          <button type="submit" class="submit-bar__main" :disabled="!canSubmit">
            {{ submitting ? '저장 중' : '저장' }}
          </button>
        </div>
      </form>
    </template>
  </main>
</template>

<style scoped>
.edit-loading {
  padding: 80px 20px;
  text-align: center;
  color: var(--color-mute);
}
.imgpicker__tile img { width: 100%; height: 100%; object-fit: cover; display: block; }
.write-error {
  margin: 12px 20px 0;
  color: var(--color-negative-darkest);
  font-size: 13px;
}
</style>
