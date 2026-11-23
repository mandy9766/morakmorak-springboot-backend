<!--
  components/layout/BottomTabBar.vue
  모바일 하단 4-탭바: 홈 / 채팅 / 글쓰기 / 마이페이지
  - 채팅/글쓰기/마이는 비로그인 시 로그인으로 redirect query 와 함께 이동.
  - 현재 라우트에 따라 active 탭 하이라이트.
-->
<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

type TabKey = 'home' | 'chat' | 'write' | 'profile'

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const isLoggedIn = computed(() => authStore.isAuthenticated)

const active = computed<TabKey>(() => {
  const n = route.name?.toString() ?? ''
  if (n.startsWith('chat')) return 'chat'
  if (n.startsWith('post-write')) return 'write'
  if (n === 'me' || n.startsWith('me-')) return 'profile'
  return 'home'
})

function go(key: TabKey) {
  const requiresAuth = key !== 'home'
  const routeName = routeForTab(key)
  if (requiresAuth && !isLoggedIn.value) {
    router.push({
      name: 'login',
      query: { redirect: router.resolve({ name: routeName }).fullPath },
    })
    return
  }
  router.push({ name: routeName })
}

function routeForTab(key: TabKey): string {
  switch (key) {
    case 'chat': return 'chat-rooms'
    case 'write': return 'post-write'
    case 'profile': return 'me'
    default: return 'posts'
  }
}
</script>

<template>
  <nav class="bottom-bar">
    <button
      type="button"
      class="tab-item"
      :class="{ 'tab-item--active': active === 'home' }"
      @click="go('home')"
    >
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <path d="m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" />
        <polyline points="9 22 9 12 15 12 15 22" />
      </svg>
      <span>홈</span>
    </button>

    <button
      type="button"
      class="tab-item"
      :class="{ 'tab-item--active': active === 'chat' }"
      @click="go('chat')"
    >
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z" />
      </svg>
      <span>채팅</span>
    </button>

    <button type="button" class="tab-item" @click="go('write')" aria-label="글쓰기">
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
        <line x1="12" y1="5" x2="12" y2="19" />
        <line x1="5" y1="12" x2="19" y2="12" />
      </svg>
      <span>글쓰기</span>
    </button>

    <button
      type="button"
      class="tab-item"
      :class="{ 'tab-item--active': active === 'profile' }"
      @click="go('profile')"
    >
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
        <circle cx="12" cy="7" r="4" />
      </svg>
      <span>마이</span>
    </button>
  </nav>
</template>

<style scoped>
:global(:root) {
  --bottom-tab-bar-height: calc(63px + env(safe-area-inset-bottom, 0px));
}

.bottom-bar {
  position: fixed; bottom: 0; left: 50%;
  transform: translateX(-50%);
  width: 100%; max-width: 480px;
  background: var(--color-canvas);
  border-top: 1px solid rgba(26, 18, 11, 0.08);
  display: grid; grid-template-columns: repeat(4, 1fr);
  z-index: 40;
  padding-bottom: env(safe-area-inset-bottom, 0);
  min-height: var(--bottom-tab-bar-height);
  box-sizing: border-box;
}
.tab-item {
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  gap: 2px; padding: 8px 0 10px;
  border: 0; background: transparent;
  color: var(--color-mute);
  font-family: var(--font-body); font-size: 11px; font-weight: 500;
  cursor: pointer;
  transition: color 160ms var(--ease-soft);
}
/* 아이콘만 분리해 떠오름/눌림을 준다 — 라벨은 자리를 유지 */
.tab-item svg {
  transition: transform 240ms var(--ease-spring);
}
.tab-item:hover { color: var(--color-ink); }
.tab-item:hover svg { transform: translateY(-3px) scale(1.12); }
.tab-item:active svg { transform: translateY(0) scale(0.86); }
.tab-item--active { color: var(--color-ink); font-weight: 700; }
/* 활성 탭은 아이콘이 살짝 떠 있는 상태 유지 */
.tab-item--active svg { transform: translateY(-2px); }
.tab-item--active:active svg { transform: translateY(0) scale(0.86); }
.tab-item--accent .tab-item__icon {
  width: 44px; height: 44px; border-radius: 50%;
  background: var(--color-primary); color: var(--color-on-primary);
  display: grid; place-items: center;
  margin-top: -16px;
  box-shadow: 0 4px 14px rgba(232, 184, 150, 0.5);
}
.tab-item--accent:active .tab-item__icon { transform: scale(0.92); }

@media (prefers-reduced-motion: reduce) {
  .tab-item svg { transition: none; }
  .tab-item:hover svg, .tab-item:active svg,
  .tab-item--active svg, .tab-item--active:active svg { transform: none; }
}
</style>
