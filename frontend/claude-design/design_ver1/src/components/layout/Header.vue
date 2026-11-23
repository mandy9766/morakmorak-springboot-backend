<!--
  components/layout/Header.vue
  메인 / 게시글 목록 등 비-인증 페이지의 공통 헤더.
  - 로그인 상태에 따라 우측 액션이 달라짐 (알림+마이 ↔ 로그인 버튼)
  - 알림 안 읽은 개수 배지(unreadCount > 0)
-->
<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

interface Props {
  /** 안 읽은 알림 수 (선택) */
  unreadCount?: number
  /** 브랜드 이름 */
  brand?: string
}
const props = withDefaults(defineProps<Props>(), {
  unreadCount: 0,
  brand: '나눔터',
})

const router = useRouter()
const authStore = useAuthStore()
const isLoggedIn = computed(() => authStore.isAuthenticated)

function goHome() {
  router.push({ name: 'posts' })
}
function goLogin() {
  router.push({ name: 'login' })
}
function goNotifications() {
  router.push({ name: 'notifications' })
}
function goProfile() {
  router.push({ name: 'me' })
}
</script>

<template>
  <header class="app-header">
    <a class="app-header__brand" @click.prevent="goHome" href="#">
      <span>{{ props.brand }}</span>
    </a>
    <div class="app-header__actions">
      <template v-if="isLoggedIn">
        <button class="icon-btn" aria-label="알림" @click="goNotifications">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
            <path d="M13.73 21a2 2 0 0 1-3.46 0" />
          </svg>
          <span v-if="props.unreadCount > 0" class="icon-btn__badge">
            {{ props.unreadCount > 9 ? '9+' : props.unreadCount }}
          </span>
        </button>
        <button class="icon-btn" aria-label="마이페이지" @click="goProfile">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
            <circle cx="12" cy="7" r="4" />
          </svg>
        </button>
      </template>
      <button v-else class="btn-login-mini" @click="goLogin">로그인</button>
    </div>
  </header>
</template>

<style scoped>
/* 헤더 스타일은 assets/main.css 의 .app-header 와 동일.
   여기서는 scoped 로 컴포넌트가 어디서든 동일하게 보이도록 복제했어요. */
.app-header {
  position: sticky; top: 0; z-index: 30;
  background: var(--color-canvas);
  padding: 14px 20px;
  display: flex; align-items: center; justify-content: space-between; gap: 12px;
  border-bottom: 1px solid rgba(26, 18, 11, 0.06);
}
.app-header__brand {
  display: flex; align-items: center; gap: 8px;
  color: var(--color-ink); text-decoration: none;
  font-family: var(--font-display);
  font-weight: 900; font-size: 22px; letter-spacing: -0.02em;
}
.app-header__brand-mark {
  width: 28px; height: 28px; border-radius: 8px;
  background: var(--color-primary); color: var(--color-on-primary);
  display: grid; place-items: center; font-size: 14px; font-weight: 900;
}
.app-header__actions { display: flex; align-items: center; gap: 4px; }
.icon-btn {
  width: 40px; height: 40px;
  border: 0; background: transparent;
  border-radius: 12px;
  display: grid; place-items: center;
  color: var(--color-ink);
  cursor: pointer; position: relative;
  transition: background 120ms ease;
}
.icon-btn:hover { background: var(--color-canvas-soft); }
.icon-btn__badge {
  position: absolute; top: 7px; right: 8px;
  min-width: 16px; height: 16px; padding: 0 4px;
  border-radius: 9999px;
  background: var(--color-negative-deep); color: #fff;
  font-size: 10px; font-weight: 700;
  display: grid; place-items: center;
  border: 2px solid var(--color-canvas);
  box-sizing: content-box;
}
.btn-login-mini {
  height: 36px; padding: 0 16px;
  border-radius: 9999px; border: 0;
  background: var(--color-primary); color: var(--color-on-primary);
  font-family: var(--font-body); font-weight: 600; font-size: 14px;
  cursor: pointer;
}
.btn-login-mini:hover { background: var(--color-primary-active); }
</style>
