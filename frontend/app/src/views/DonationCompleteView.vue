<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { usePost } from '@/composables/usePost'
import { useDonation } from '@/composables/useDonation'
import type { PostDetail } from '@/types/post'

const route = useRoute()
const router = useRouter()
const { fetchPostDetail } = usePost()
const donation = useDonation()

const post = ref<PostDetail | null>(null)
const loading = ref(true)
const error = ref('')
const completing = ref(false)
const completed = ref(false)

const postId = computed(() => Number(route.params.postId))
const canComplete = computed(() =>
  post.value?.tradeType === 'DONATION' &&
  (post.value.status === 'RESERVED' || post.value.status === 'IN_TRADE') &&
  !completed.value,
)

async function load() {
  loading.value = true
  error.value = ''
  try {
    post.value = await fetchPostDetail(postId.value)
    completed.value = post.value.status === 'COMPLETED'
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '게시글을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

async function complete() {
  if (!canComplete.value || completing.value) return
  if (!window.confirm('나눔을 완료 처리할까요?')) return
  completing.value = true
  error.value = ''
  try {
    await donation.completeDonation(postId.value)
    completed.value = true
    post.value = await fetchPostDetail(postId.value)
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '나눔 완료 처리에 실패했어요.'
  } finally {
    completing.value = false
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
      <div class="topbar__title">나눔 완료</div>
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
      <section class="complete-hero">
        <div class="complete-hero__mark">
          <svg v-if="completed" width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
            <path d="m20 6-11 11-5-5" />
          </svg>
          <svg v-else width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M12 8v4l3 3" /><circle cx="12" cy="12" r="9" />
          </svg>
        </div>
        <h1 class="complete-hero__title">{{ completed ? '나눔이 완료됐어요' : '거래를 완료할까요?' }}</h1>
        <p class="complete-hero__sub">
          {{ completed ? '양쪽 매너 온도가 함께 반영됐어요.' : '물품 전달이 끝난 뒤 완료 처리해 주세요.' }}
        </p>
      </section>

      <section class="complete-card">
        <div class="complete-card__avatar">{{ post.title.slice(0, 1) }}</div>
        <div>
          <div class="complete-card__label">나눔글</div>
          <div class="complete-card__name">{{ post.title }}</div>
          <div class="complete-card__meta">{{ post.status }}</div>
        </div>
      </section>

      <div class="temp-impact">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M12 2v20M5 12h14" />
        </svg>
        <span>완료 시 양쪽 온도에 <strong>+0.5</strong>가 반영돼요.</span>
      </div>

      <p v-if="error" class="donation-view__error">{{ error }}</p>
      <p v-if="!canComplete && !completed" class="donation-view__error">선택된 신청자가 있어야 완료 처리할 수 있어요.</p>

      <div class="flow-modal__footer donation-view__footer">
        <button type="button" class="flow-modal__btn flow-modal__btn--ghost" @click="router.push({ name: 'post-detail', params: { postId } })">
          게시글로
        </button>
        <button
          v-if="!completed"
          type="button"
          class="flow-modal__btn flow-modal__btn--primary"
          :disabled="!canComplete || completing"
          @click="complete"
        >
          {{ completing ? '완료 중' : '완료 처리' }}
        </button>
      </div>
    </template>
  </main>
</template>

<style scoped>
.donation-view__error {
  margin: 12px 20px 0;
  color: var(--color-negative-darkest);
  font-size: 13px;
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
