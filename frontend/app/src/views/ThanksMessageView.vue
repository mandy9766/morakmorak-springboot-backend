<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useTemperature } from '@/composables/useTemperature'

const route = useRoute()
const router = useRouter()
const api = useTemperature()

const content = ref('')
const done = ref(false)
const localError = ref('')
const tradeId = computed(() => Number(route.params.tradeId))
const isSubmitting = computed(() => api.loading.value)
const errorMessage = computed(() => localError.value || api.error.value)

async function submit() {
  localError.value = ''
  try {
    await api.sendThanksMessage(tradeId.value, content.value.trim())
    done.value = true
  } catch (e) {
    localError.value = e instanceof HttpError ? e.message : '감사 메시지 전송에 실패했어요.'
  }
}
</script>

<template>
  <main class="shell shell--mypage-sub shell--action">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">감사 메시지</div>
      <div class="iconbtn__group" />
    </header>

    <section class="thanks-form">
      <span class="thanks-form__eyebrow">거래 #{{ tradeId }}</span>
      <h1>거래 상대에게 마음을 남겨요</h1>
      <textarea
        v-model="content"
        class="thanks-form__textarea"
        maxlength="1000"
        :disabled="done"
        placeholder="따뜻했던 거래 경험을 적어 주세요"
      />
      <div class="thanks-form__meta">
        <span>{{ content.trim().length }}/1000</span>
      </div>
      <p v-if="errorMessage" class="thanks-form__error">{{ errorMessage }}</p>
      <p v-if="done" class="thanks-form__done">감사 메시지를 보냈어요.</p>
    </section>

    <div class="action-bar">
      <button type="button" class="action-bar__btn action-bar__btn--secondary" @click="router.push({ name: 'me-trades', query: { status: 'COMPLETED' } })">
        거래 목록
      </button>
      <button
        type="button"
        class="action-bar__btn action-bar__btn--primary"
        :disabled="isSubmitting || done || content.trim().length === 0"
        @click="submit"
      >
        {{ isSubmitting ? '전송 중' : '보내기' }}
      </button>
    </div>
  </main>
</template>

<style scoped>
.thanks-form {
  margin: 18px 20px;
  padding: 20px;
  border: 1px solid var(--color-line, #e8e0d6);
  border-radius: 8px;
  background: var(--color-surface, #fff);
}
.thanks-form__eyebrow { color: var(--color-primary, #c98a4b); font-size: 13px; font-weight: 800; }
.thanks-form h1 { margin: 8px 0 16px; font-size: 20px; color: var(--color-ink); }
.thanks-form__textarea {
  width: 100%;
  min-height: 180px;
  box-sizing: border-box;
  border: 1px solid var(--color-line, #e8e0d6);
  border-radius: 8px;
  padding: 14px;
  font: inherit;
  line-height: 1.55;
  resize: vertical;
}
.thanks-form__meta { display: flex; justify-content: flex-end; margin-top: 8px; color: var(--color-mute); font-size: 12px; }
.thanks-form__error { color: #c2542e; font-size: 13px; }
.thanks-form__done { color: var(--color-positive-deep, #427b4a); font-weight: 800; }
</style>
