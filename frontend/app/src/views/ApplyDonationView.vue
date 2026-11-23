<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { usePost } from '@/composables/usePost'
import { useDonation } from '@/composables/useDonation'
import type { PostDetail } from '@/types/post'
import { mediaUrl } from '@/utils/media'

const route = useRoute()
const router = useRouter()
const { fetchPostDetail } = usePost()
const donation = useDonation()

const post = ref<PostDetail | null>(null)
const loading = ref(true)
const error = ref('')
const applicationId = ref<number | null>(null)
const submitting = ref(false)
const message = ref('')

const postId = computed(() => Number(route.params.postId))
const canApply = computed(() => post.value?.tradeType === 'DONATION' && post.value.status === 'OPEN')
const region = computed(() => post.value?.region || '지역 미입력')

function formatDate(value?: string) {
  if (!value) return ''
  return new Date(value).toLocaleString('ko-KR', {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    post.value = await fetchPostDetail(postId.value)
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '게시글을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (!canApply.value || submitting.value) return
  submitting.value = true
  error.value = ''
  try {
    const result = await donation.apply(postId.value, message.value)
    applicationId.value = result.applicationId
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '나눔 신청에 실패했어요.'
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
      <div class="topbar__title">나눔 신청</div>
      <span />
    </header>

    <template v-if="loading">
      <div class="detail-loading">불러오는 중</div>
    </template>

    <template v-else-if="error && !post">
      <div class="errorbox">
        {{ error }}<br />
        <button type="button" @click="load">다시 시도</button>
      </div>
    </template>

    <template v-else-if="post">
      <section v-if="applicationId" class="complete-hero">
        <div class="complete-hero__mark">
          <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
            <path d="m20 6-11 11-5-5" />
          </svg>
        </div>
        <h1 class="complete-hero__title">신청이 완료됐어요</h1>
        <p class="complete-hero__sub">작성자가 신청자를 선택하면 알림으로 알려드릴게요.</p>
      </section>

      <section v-else class="complete-hero">
        <div class="complete-hero__mark">
          <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M12 5v14M5 12h14" />
          </svg>
        </div>
        <h1 class="complete-hero__title">이 나눔에 신청할까요?</h1>
        <p class="complete-hero__sub">신청 후 작성자가 선택하면 거래 채팅방이 열려요.</p>
      </section>

      <section class="post-summary donation-view__summary">
        <div class="post-summary__thumb">
          <img v-if="post.thumbnailUrl" :src="mediaUrl(post.thumbnailUrl)" :alt="post.title" />
          <div v-else class="donation-view__thumb-empty">{{ post.title.slice(0, 1) }}</div>
        </div>
        <div class="post-summary__body">
          <div class="post-summary__title">{{ post.title }}</div>
          <div class="post-summary__meta">{{ post.category }} · {{ region }} · {{ formatDate(post.createdAt) }}</div>
        </div>
      </section>

      <p v-if="error" class="donation-view__error">{{ error }}</p>
      <p v-if="!canApply && !applicationId" class="donation-view__error">지금은 신청할 수 없는 나눔이에요.</p>

      <section v-if="!applicationId" class="donation-message">
        <label class="donation-message__label" for="donation-message">판매자에게 전할 한마디</label>
        <textarea
          id="donation-message"
          v-model="message"
          class="donation-message__textarea"
          maxlength="300"
          placeholder="제가 꼭 필요해요, 깨끗이 쓸게요"
          :disabled="submitting"
        />
        <div class="donation-message__counter">{{ message.length }}/300</div>
      </section>

      <div class="flow-modal__footer donation-view__footer">
        <button type="button" class="flow-modal__btn flow-modal__btn--ghost" @click="router.push({ name: 'post-detail', params: { postId } })">
          게시글로
        </button>
        <button
          v-if="!applicationId"
          type="button"
          class="flow-modal__btn flow-modal__btn--primary"
          :disabled="!canApply || submitting"
          @click="submit"
        >
          {{ submitting ? '신청 중' : '신청하기' }}
        </button>
      </div>
    </template>
  </main>
</template>

<style scoped>
.donation-view__summary {
  margin-top: 4px;
}
.post-summary__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.donation-view__thumb-empty {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
  color: var(--color-mute);
  font-weight: 700;
}
.donation-view__error {
  margin: 12px 20px 0;
  color: var(--color-negative-darkest);
  font-size: 13px;
}
.donation-message {
  margin: 16px 20px 96px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.donation-message__label {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-ink);
}
.donation-message__textarea {
  width: 100%;
  min-height: 112px;
  resize: vertical;
  border: 1px solid rgba(20, 17, 13, 0.12);
  border-radius: 12px;
  background: var(--color-canvas);
  color: var(--color-ink);
  font-family: var(--font-body);
  font-size: 15px;
  line-height: 22px;
  padding: 12px 14px;
  outline: none;
}
.donation-message__textarea::placeholder {
  color: var(--color-mute);
}
.donation-message__textarea:focus {
  border-color: var(--color-ink);
}
.donation-message__textarea:disabled {
  background: var(--color-canvas-soft);
  color: var(--color-mute);
}
.donation-message__counter {
  text-align: right;
  font-size: 11px;
  color: var(--color-mute);
  font-variant-numeric: tabular-nums;
}
.donation-view__footer {
  position: fixed;
  bottom: var(--bottom-tab-bar-height, 0px);
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  max-width: 480px;
}
</style>
