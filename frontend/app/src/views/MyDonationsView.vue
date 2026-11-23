<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import BaseTabs from '@/components/common/BaseTabs.vue'
import Pagination from '@/components/common/Pagination.vue'
import { useMyPageLists } from '@/composables/useMyPageLists'
import type { MyDonation, MyDonationStatusFilter } from '@/types/mypageLists'

const router = useRouter()
const api = useMyPageLists()
const status = ref<MyDonationStatusFilter>('')
const donations = ref<MyDonation[]>([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const error = ref('')

const tabs = [
  { value: '', label: '전체' },
  { value: 'WAITING', label: '대기 중' },
  { value: 'SELECTED', label: '선택' },
  { value: 'COMPLETED', label: '거래 완료' },
  { value: 'REJECTED', label: '거절' },
  { value: 'CANCELED', label: '취소' },
]

const STATUS_LABEL: Record<string, string> = {
  WAITING: '대기 중',
  SELECTED: '선택',
  COMPLETED: '거래 완료',
  REJECTED: '거절',
  CANCELED: '취소',
}

function formatDate(value: string) {
  return new Date(value).toLocaleString('ko-KR', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

async function load(nextPage = 0) {
  error.value = ''
  try {
    const result = await api.fetchMyDonations(nextPage, status.value)
    donations.value = result.content
    page.value = result.page
    totalPages.value = result.totalPages
    totalElements.value = result.totalElements
  } catch {
    error.value = api.error.value || '나눔 신청 내역을 불러오지 못했어요.'
  }
}

watch(status, () => load(0))
onMounted(() => load(0))
</script>

<template>
  <main class="shell">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">나눔 신청 내역</div>
      <div class="iconbtn__group" />
    </header>

    <BaseTabs v-model="status" :tabs="tabs" class="donation-tabs" />
    <div v-if="api.loading.value && donations.length === 0" class="state">불러오는 중</div>
    <div v-else-if="error" class="state state--error">{{ error }}<br /><button type="button" @click="load(page)">다시 시도</button></div>
    <div v-else-if="donations.length === 0" class="state">나눔 신청 내역이 없어요.</div>
    <template v-else>
      <ul class="list">
        <li
          v-for="donation in donations"
          :key="donation.applicationId"
          class="list__item"
          @click="router.push({ name: 'post-detail', params: { postId: donation.postId } })"
        >
          <div>
            <strong>{{ donation.title }}</strong>
            <p>{{ donation.providerNickname }} · {{ formatDate(donation.appliedAt) }}</p>
            <p v-if="donation.message" class="list__message">{{ donation.message }}</p>
          </div>
          <div class="list__side">
            <em :class="`status--${donation.candidateStatus.toLowerCase()}`">
              {{ STATUS_LABEL[donation.candidateStatus] ?? donation.candidateStatus }}
            </em>
          </div>
        </li>
      </ul>
      <Pagination :page="page" :total-pages="totalPages" @change="load" />
    </template>
  </main>
</template>

<style scoped>
.state { padding: 80px 20px; text-align: center; color: var(--color-mute); }
.donation-tabs {
  border-bottom: 1px solid rgba(20, 17, 13, 0.06);
}
.list { list-style: none; margin: 0; padding: 8px 20px; }
.list__item { display: flex; justify-content: space-between; gap: 12px; padding: 14px 0; border-bottom: 1px solid var(--color-line, #e8e0d6); cursor: pointer; }
.list__item strong { display: block; font-size: 15px; }
.list__item p { margin: 4px 0 0; color: var(--color-mute); font-size: 12px; }
.list__message {
  max-width: 100%;
  color: var(--color-body) !important;
  line-height: 18px;
  white-space: pre-wrap;
  word-break: break-word;
}
.list__side { text-align: right; white-space: nowrap; padding-top: 2px; }
.list__side em { display: inline-block; font-style: normal; font-size: 12px; border-radius: 999px; padding: 2px 8px; background: var(--color-canvas-soft, #f5f0eb); color: var(--color-mute); }
.status--selected { background: var(--color-primary, #c98a4b) !important; color: #fff !important; }
.status--completed { background: var(--color-ink, #1d1b18) !important; color: #fff !important; }
.status--waiting { background: var(--color-canvas-soft, #f5f0eb); color: var(--color-ink); }
</style>
