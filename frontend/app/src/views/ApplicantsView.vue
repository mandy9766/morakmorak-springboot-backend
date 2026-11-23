<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { usePost } from '@/composables/usePost'
import { useDonation } from '@/composables/useDonation'
import type { ShareApplicant } from '@/types/donation'
import type { PostDetail } from '@/types/post'

type SortMode = 'APPLIED' | 'TEMPERATURE' | 'DONATION'

const route = useRoute()
const router = useRouter()
const { fetchPostDetail } = usePost()
const donation = useDonation()

const post = ref<PostDetail | null>(null)
const applicants = ref<ShareApplicant[]>([])
const selectedId = ref<number | null>(null)
const loading = ref(true)
const error = ref('')
const selectingId = ref<number | null>(null)
const sortMode = ref<SortMode>('APPLIED')

const postId = computed(() => Number(route.params.postId))
const sortedApplicants = computed(() => {
  const copied = [...applicants.value]
  if (sortMode.value === 'TEMPERATURE') {
    return copied.sort((a, b) => Number(b.temperature ?? 0) - Number(a.temperature ?? 0))
  }
  if (sortMode.value === 'DONATION') {
    return copied.sort((a, b) => Number(b.donationGivenCount ?? 0) - Number(a.donationGivenCount ?? 0))
  }
  return copied.sort((a, b) => new Date(a.appliedAt).getTime() - new Date(b.appliedAt).getTime())
})
const selectedApplicant = computed(() => applicants.value.find((applicant) => applicant.applicationId === selectedId.value) ?? null)

function formatDate(value?: string) {
  if (!value) return ''
  return new Date(value).toLocaleString('ko-KR', {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

function formatTemperature(value?: number | null) {
  return `${Number(value ?? 36.5).toFixed(1)}°C`
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [postDetail, applicantList] = await Promise.all([
      fetchPostDetail(postId.value),
      donation.fetchApplicants(postId.value),
    ])
    post.value = postDetail
    applicants.value = applicantList
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '신청자 목록을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

async function choose(applicant: ShareApplicant) {
  if (selectingId.value) return
  if (!window.confirm(`${applicant.nickname}님을 선택할까요?`)) return
  selectingId.value = applicant.applicationId
  error.value = ''
  try {
    await donation.selectApplicant(postId.value, applicant.applicationId)
    selectedId.value = applicant.applicationId
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '신청자를 선택하지 못했어요.'
  } finally {
    selectingId.value = null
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
      <div class="topbar__title">신청자</div>
      <button type="button" class="iconbtn" aria-label="새로고침" @click="load">
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M21 12a9 9 0 0 1-15.5 6.3L3 16" /><path d="M3 21v-5h5" />
          <path d="M3 12a9 9 0 0 1 15.5-6.3L21 8" /><path d="M21 3v5h-5" />
        </svg>
      </button>
    </header>

    <template v-if="loading">
      <div class="detail-loading">불러오는 중</div>
    </template>

    <template v-else-if="error && applicants.length === 0">
      <div class="errorbox">
        {{ error }}<br />
        <button type="button" @click="load">다시 시도</button>
      </div>
    </template>

    <template v-else>
      <section class="applicant-summary">
        <h1 class="applicant-summary__title">{{ post?.title || '나눔글' }}</h1>
        <div class="applicant-summary__meta">
          <span class="applicant-summary__count"><strong>{{ applicants.length }}</strong>명 신청</span>
          <span>{{ post?.status === 'OPEN' ? '선택 가능' : '선택 완료' }}</span>
        </div>
      </section>

      <section v-if="selectedApplicant" class="complete-card">
        <div class="complete-card__avatar">{{ selectedApplicant.nickname.slice(0, 1) }}</div>
        <div>
          <div class="complete-card__label">선택된 신청자</div>
          <div class="complete-card__name">{{ selectedApplicant.nickname }}</div>
          <div class="complete-card__meta">거래 채팅방이 생성됐어요.</div>
        </div>
      </section>

      <section class="applicant-sort">
        <div class="applicant-sort__tabs">
          <button
            type="button"
            class="applicant-sort__tab"
            :class="{ 'applicant-sort__tab--active': sortMode === 'APPLIED' }"
            @click="sortMode = 'APPLIED'"
          >
            신청순
          </button>
          <button
            type="button"
            class="applicant-sort__tab"
            :class="{ 'applicant-sort__tab--active': sortMode === 'TEMPERATURE' }"
            @click="sortMode = 'TEMPERATURE'"
          >
            온도순
          </button>
          <button
            type="button"
            class="applicant-sort__tab"
            :class="{ 'applicant-sort__tab--active': sortMode === 'DONATION' }"
            @click="sortMode = 'DONATION'"
          >
            나눔순
          </button>
        </div>
        <span class="applicant-sort__hint">한 명만 선택할 수 있어요</span>
      </section>

      <p v-if="error" class="donation-view__error">{{ error }}</p>

      <section v-if="sortedApplicants.length === 0" class="empty">아직 신청자가 없어요.</section>
      <section v-else class="applicant-list">
        <article
          v-for="applicant in sortedApplicants"
          :key="applicant.applicationId"
          class="applicant-card"
          :class="{ 'applicant-card--chosen': selectedId === applicant.applicationId }"
        >
          <div class="applicant-card__avatar">{{ applicant.nickname.slice(0, 1) }}</div>
          <div class="applicant-card__body">
            <div class="applicant-card__head">
              <span class="applicant-card__name">{{ applicant.nickname }}</span>
              <span class="applicant-card__metrics">
                <span class="applicant-card__temp">{{ formatTemperature(applicant.temperature) }}</span>
                <span class="applicant-card__donation">🌱 나눔 {{ applicant.donationGivenCount ?? 0 }}회</span>
              </span>
            </div>
            <div class="applicant-card__meta">신청 {{ formatDate(applicant.appliedAt) }}</div>
            <p v-if="applicant.message" class="applicant-card__message">{{ applicant.message }}</p>
          </div>
          <div class="applicant-card__actions">
            <span
              v-if="selectedId === applicant.applicationId"
              class="applicant-card__status applicant-card__status--chosen"
            >선택됨</span>
            <button
              v-else
              type="button"
              class="applicant-card__btn applicant-card__btn--choose"
              :disabled="!!selectedId || !!selectingId"
              @click="choose(applicant)"
            >
              {{ selectingId === applicant.applicationId ? '선택 중' : '선택' }}
            </button>
          </div>
        </article>
      </section>

      <div v-if="selectedApplicant" class="flow-modal__footer donation-view__footer">
        <button type="button" class="flow-modal__btn flow-modal__btn--ghost" @click="router.push({ name: 'post-detail', params: { postId } })">
          게시글로
        </button>
        <button type="button" class="flow-modal__btn flow-modal__btn--primary" @click="router.push({ name: 'donation-complete', params: { postId } })">
          완료 처리
        </button>
      </div>
    </template>
  </main>
</template>

<style scoped>
.applicant-list {
  padding-bottom: 88px;
}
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
.applicant-card__btn:disabled {
  background: var(--color-canvas-soft);
  border-color: transparent;
  color: var(--color-mute);
  cursor: not-allowed;
}
.applicant-card__metrics {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  justify-content: flex-end;
}
.applicant-card__donation {
  color: #2f8f46;
  font-size: 12.5px;
  font-weight: 700;
  white-space: nowrap;
}
.applicant-card__message {
  margin: 8px 0 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--color-canvas-soft);
  color: var(--color-body);
  font-size: 12.5px;
  line-height: 18px;
  white-space: pre-wrap;
  word-break: break-word;
}
</style>
