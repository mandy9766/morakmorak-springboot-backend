<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useTemperature } from '@/composables/useTemperature'
import type { TemperatureHistory } from '@/types/temperature'

const router = useRouter()
const api = useTemperature()
const histories = ref<TemperatureHistory[]>([])
const error = ref('')

onMounted(load)

async function load() {
  error.value = ''
  try {
    histories.value = await api.fetchTemperatureHistories()
  } catch {
    error.value = api.error.value || '온도 이력을 불러오지 못했어요.'
  }
}

function reasonLabel(reason: string) {
  return reason === 'TRADE_COMPLETED' ? '거래 완료' : reason
}

function dateLabel(value: string) {
  const date = new Date(value)
  return `${date.getFullYear()}.${`${date.getMonth() + 1}`.padStart(2, '0')}.${`${date.getDate()}`.padStart(2, '0')}`
}

function deltaLabel(value: number) {
  return `${value > 0 ? '+' : ''}${Number(value).toFixed(1)}도`
}
</script>

<template>
  <main class="shell shell--mypage-sub">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">온도 변화 이력</div>
      <div class="iconbtn__group" />
    </header>

    <section class="review-panel">
      <div v-if="api.loading.value && histories.length === 0" class="mp-empty review-panel__empty">
        <p class="mp-empty__desc">온도 이력을 불러오는 중이에요.</p>
      </div>
      <div v-else-if="error" class="mp-empty review-panel__empty">
        <h2 class="mp-empty__title">온도 이력을 불러오지 못했어요</h2>
        <p class="mp-empty__desc">{{ error }}</p>
        <button type="button" class="mp-empty__btn" @click="load">다시 시도</button>
      </div>
      <div v-else-if="histories.length === 0" class="mp-empty review-panel__empty">
        <h2 class="mp-empty__title">아직 온도 변화가 없어요</h2>
        <p class="mp-empty__desc">거래가 완료되면 온도 변화가 여기에 쌓여요.</p>
      </div>

      <div v-else class="review-list">
        <article v-for="history in histories" :key="history.temperatureHistoryId" class="review-row">
          <span class="review-row__mark" :class="{ 'review-row__mark--down': history.changeValue < 0 }">
            {{ deltaLabel(history.changeValue) }}
          </span>
          <span class="review-row__body">
            <strong>{{ reasonLabel(history.reason) }}</strong>
            <small>거래 #{{ history.tradeId }} · {{ dateLabel(history.createdAt) }}</small>
          </span>
        </article>
      </div>
    </section>
  </main>
</template>

<style scoped>
.review-panel { background: var(--color-canvas); min-height: calc(100vh - 64px); }
.review-panel__empty { padding-top: 72px; }
.review-list { display: flex; flex-direction: column; }
.review-row {
  display: grid;
  grid-template-columns: 72px minmax(0, 1fr);
  gap: 14px;
  align-items: center;
  padding: 16px 20px;
  border-bottom: 1px solid rgba(20, 17, 13, .06);
}
.review-row__mark {
  height: 38px;
  border-radius: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: rgba(87, 148, 97, .12);
  color: var(--color-positive-deep, #427b4a);
  font-size: 13px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.review-row__mark--down {
  background: rgba(194, 84, 46, .12);
  color: #c2542e;
}
.review-row__body { min-width: 0; display: flex; flex-direction: column; gap: 4px; }
.review-row__body strong { font-size: 15px; color: var(--color-ink); }
.review-row__body small { color: var(--color-mute); font-size: 12.5px; }
</style>
