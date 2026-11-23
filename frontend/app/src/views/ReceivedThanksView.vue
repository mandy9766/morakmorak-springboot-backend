<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useTemperature } from '@/composables/useTemperature'
import type { ThanksMessage } from '@/types/temperature'

const router = useRouter()
const api = useTemperature()
const messages = ref<ThanksMessage[]>([])
const error = ref('')

onMounted(load)

async function load() {
  error.value = ''
  try {
    messages.value = await api.fetchReceivedThanks()
  } catch {
    error.value = api.error.value || '받은 감사 메시지를 불러오지 못했어요.'
  }
}

function dateLabel(value: string) {
  const date = new Date(value)
  return `${date.getFullYear()}.${`${date.getMonth() + 1}`.padStart(2, '0')}.${`${date.getDate()}`.padStart(2, '0')}`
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
      <div class="topbar__title">받은 감사 메시지</div>
      <div class="iconbtn__group" />
    </header>

    <section class="thanks-panel">
      <div v-if="api.loading.value && messages.length === 0" class="mp-empty thanks-panel__empty">
        <p class="mp-empty__desc">감사 메시지를 불러오는 중이에요.</p>
      </div>
      <div v-else-if="error" class="mp-empty thanks-panel__empty">
        <h2 class="mp-empty__title">감사 메시지를 불러오지 못했어요</h2>
        <p class="mp-empty__desc">{{ error }}</p>
        <button type="button" class="mp-empty__btn" @click="load">다시 시도</button>
      </div>
      <div v-else-if="messages.length === 0" class="mp-empty thanks-panel__empty">
        <h2 class="mp-empty__title">받은 감사 메시지가 없어요</h2>
        <p class="mp-empty__desc">완료된 거래에서 상대가 남긴 메시지가 여기에 보여요.</p>
      </div>

      <div v-else class="thanks-list">
        <article v-for="message in messages" :key="message.thanksMessageId" class="thanks-card">
          <div class="thanks-card__head">
            <strong>{{ message.senderNickname }}</strong>
            <span>{{ dateLabel(message.createdAt) }}</span>
          </div>
          <p>{{ message.content }}</p>
          <small>거래 #{{ message.tradeId }}</small>
        </article>
      </div>
    </section>
  </main>
</template>

<style scoped>
.thanks-panel { min-height: calc(100vh - 64px); background: var(--color-canvas-soft); padding: 12px 16px 28px; }
.thanks-panel__empty { margin-top: 48px; background: var(--color-canvas); border-radius: 8px; }
.thanks-list { display: flex; flex-direction: column; gap: 10px; }
.thanks-card {
  padding: 16px;
  border: 1px solid rgba(20, 17, 13, .08);
  border-radius: 8px;
  background: var(--color-canvas);
}
.thanks-card__head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.thanks-card__head strong { font-size: 15px; color: var(--color-ink); }
.thanks-card__head span, .thanks-card small { color: var(--color-mute); font-size: 12px; }
.thanks-card p { margin: 12px 0 10px; color: var(--color-body); font-size: 14px; line-height: 1.55; white-space: pre-wrap; }
</style>
