<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()
const tradeId = ref('')

function goComplete() {
  const id = Number(tradeId.value)
  if (!Number.isFinite(id) || id <= 0) return
  router.push({ name: 'trade-complete', params: { tradeId: id } })
}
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
      <div class="topbar__title">거래</div>
      <div class="iconbtn__group" />
    </header>

    <section class="trade-hub">
      <h1>거래 확인</h1>
      <p>현재 백엔드는 경매 거래 구매확정/취소 API를 제공합니다. 거래 번호를 알고 있으면 바로 처리할 수 있어요.</p>
      <label for="trade-id">거래 번호</label>
      <input id="trade-id" v-model="tradeId" inputmode="numeric" placeholder="예: 12" />
      <button type="button" :disabled="!tradeId.trim()" @click="goComplete">거래 확인으로</button>
    </section>
  </main>
</template>

<style scoped>
.trade-hub { margin: 18px 20px; padding: 20px; border: 1px solid var(--color-line, #e8e0d6); border-radius: 18px; background: #fff; }
.trade-hub h1 { margin: 0 0 8px; font-size: 20px; }
.trade-hub p, .trade-hub label { color: var(--color-mute, #8a8178); font-size: 13px; line-height: 1.5; }
.trade-hub label { display: block; margin-top: 16px; }
.trade-hub input { width: 100%; box-sizing: border-box; border: 1px solid var(--color-line, #e8e0d6); border-radius: 12px; padding: 12px; margin-top: 6px; font: inherit; }
.trade-hub button { width: 100%; margin-top: 14px; border: 0; border-radius: 12px; padding: 13px 0; background: var(--color-primary, #c98a4b); color: #fff; font-weight: 700; }
.trade-hub button:disabled { opacity: .5; }
</style>
