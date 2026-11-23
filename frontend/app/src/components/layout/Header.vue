<!--
  components/layout/Header.vue
  메인 / 게시글 목록 등 비-인증 페이지의 공통 헤더.
  - 로그인 상태에 따라 우측 액션이 달라짐 (알림 ↔ 로그인 버튼)
  - 알림 안 읽은 개수 배지(unreadCount > 0)
-->
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  createNotificationSocket,
  notificationUnreadCount,
  setNotificationUnreadCount,
  useNotification,
} from '@/composables/useNotification'
import { useAuthStore } from '@/stores/auth'
import type { NotificationItem } from '@/types/notification'

interface Props {
  /** 안 읽은 알림 수 (선택) */
  unreadCount?: number
  /** 브랜드 이름 */
  brand?: string
}
const props = withDefaults(defineProps<Props>(), {
  unreadCount: 0,
  brand: '🌿 모락',
})

const router = useRouter()
const authStore = useAuthStore()
const notificationApi = useNotification()
const isLoggedIn = computed(() => authStore.isAuthenticated)
let notificationSocket: ReturnType<typeof createNotificationSocket> | null = null
const displayedUnreadCount = computed(() => Math.max(props.unreadCount, notificationUnreadCount.value))
const badgeText = computed(() => displayedUnreadCount.value > 99 ? '99+' : String(displayedUnreadCount.value))

// 알림 hover 미리보기 — 벨에 마우스를 올리면 최근 3개가 부드럽게 내려온다.
const panelOpen = ref(false)
const recentItems = ref<NotificationItem[]>([])
const recentLoading = ref(false)
let closeTimer: ReturnType<typeof setTimeout> | null = null

function formatRel(value?: string | null) {
  if (!value) return ''
  const diff = Date.now() - new Date(value).getTime()
  const minute = 60 * 1000
  const hour = 60 * minute
  const day = 24 * hour
  if (diff < minute) return '방금'
  if (diff < hour) return `${Math.floor(diff / minute)}분 전`
  if (diff < day) return `${Math.floor(diff / hour)}시간 전`
  if (diff < 7 * day) return `${Math.floor(diff / day)}일 전`
  return new Date(value).toLocaleDateString('ko-KR', { month: 'numeric', day: 'numeric' })
}

async function loadRecent() {
  if (!authStore.isAuthenticated) return
  recentLoading.value = true
  try {
    recentItems.value = await notificationApi.list(undefined, 3)
  } catch {
    /* 미리보기 실패는 조용히 무시 — 클릭하면 전체 페이지로 이동 */
  } finally {
    recentLoading.value = false
  }
}

function openPanel() {
  if (!isLoggedIn.value) return
  if (closeTimer) { clearTimeout(closeTimer); closeTimer = null }
  panelOpen.value = true
  void loadRecent()
}

function scheduleClose() {
  if (closeTimer) clearTimeout(closeTimer)
  closeTimer = setTimeout(() => { panelOpen.value = false }, 160)
}

async function openRecent(item: NotificationItem) {
  panelOpen.value = false
  if (item.targetUrl) {
    await router.push(item.targetUrl)
  } else {
    goNotifications()
  }
}

async function refreshUnreadCount() {
  if (!authStore.isAuthenticated) {
    setNotificationUnreadCount(0)
    return
  }
  try {
    await notificationApi.unreadCount()
  } catch {
    setNotificationUnreadCount(props.unreadCount)
  }
}

function connectNotificationSocket() {
  notificationSocket?.close()
  notificationSocket = null
  if (!authStore.token || !authStore.user?.memberId) return
  notificationSocket = createNotificationSocket(authStore.token, authStore.user.memberId, () => {
    void refreshUnreadCount()
  })
}

watch(
  () => authStore.token,
  () => {
    void refreshUnreadCount()
    connectNotificationSocket()
  },
)

onMounted(() => {
  void refreshUnreadCount()
  connectNotificationSocket()
})
onBeforeUnmount(() => {
  notificationSocket?.close()
  if (closeTimer) clearTimeout(closeTimer)
})

function goHome() {
  router.push({ name: 'posts' })
}
function goLogin() {
  router.push({ name: 'login' })
}
function goNotifications() {
  router.push({ name: 'notifications' })
}
</script>

<template>
  <header class="app-header">
    <a class="app-header__brand" @click.prevent="goHome" href="#">
      <span>{{ props.brand }}</span>
    </a>
    <div class="app-header__actions">
      <template v-if="isLoggedIn">
        <div class="notif-hover" @mouseenter="openPanel" @mouseleave="scheduleClose">
          <button class="icon-btn" aria-label="알림" @click="goNotifications">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
              <path d="M13.73 21a2 2 0 0 1-3.46 0" />
            </svg>
            <span v-if="displayedUnreadCount > 0" class="icon-btn__badge">
              {{ badgeText }}
            </span>
          </button>

          <Transition name="notif-pop">
            <div v-if="panelOpen" class="notif-pop" role="menu">
              <div class="notif-pop__head">
                <span>알림</span>
                <span v-if="displayedUnreadCount > 0" class="notif-pop__count">{{ badgeText }}</span>
              </div>

              <div v-if="recentLoading && recentItems.length === 0" class="notif-pop__empty">
                불러오는 중…
              </div>
              <div v-else-if="recentItems.length === 0" class="notif-pop__empty">
                새 알림이 없어요.
              </div>
              <ul v-else class="notif-pop__list">
                <li
                  v-for="(item, i) in recentItems"
                  :key="item.notificationId"
                  class="notif-pop__item"
                  :class="{ 'is-unread': !item.read }"
                  :style="{ '--i': i }"
                  role="menuitem"
                  @click="openRecent(item)"
                >
                  <span v-if="!item.read" class="notif-pop__dot" />
                  <span class="notif-pop__text">
                    <strong>{{ item.title }}</strong>
                    <small v-if="item.content">{{ item.content }}</small>
                  </span>
                  <time>{{ formatRel(item.createdAt) }}</time>
                </li>
              </ul>

              <button type="button" class="notif-pop__all" @click="goNotifications">
                전체 알림 보기
              </button>
            </div>
          </Transition>
        </div>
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
  transition: background 160ms var(--ease-soft),
              transform 220ms var(--ease-spring);
}
.icon-btn:hover  { background: var(--color-canvas-soft); transform: translateY(-2px) scale(1.06); }
.icon-btn:active { transform: scale(0.92); }
.icon-btn__badge {
  position: absolute; top: 2px; right: 2px;
  transform: translate(35%, -35%);
  min-width: 18px; height: 18px; padding: 0 5px;
  border-radius: 9999px;
  background: var(--color-negative-deep); color: #fff;
  font-size: 10px; font-weight: 800;
  line-height: 1;
  display: grid; place-items: center;
  border: 2px solid var(--color-canvas);
  box-sizing: border-box;
  font-variant-numeric: tabular-nums;
  pointer-events: none;
  z-index: 1;
}
.btn-login-mini {
  height: 36px; padding: 0 16px;
  border-radius: 9999px; border: 0;
  background: var(--color-primary); color: var(--color-on-primary);
  font-family: var(--font-body); font-weight: 600; font-size: 14px;
  cursor: pointer;
}
.btn-login-mini {
  transition: background 160ms var(--ease-soft),
              transform 220ms var(--ease-spring),
              box-shadow 220ms var(--ease-spring);
}
.btn-login-mini:hover  { background: var(--color-primary-active); transform: translateY(-2px); box-shadow: var(--shadow-soft); }
.btn-login-mini:active { transform: translateY(1px) scale(0.97); box-shadow: none; }

/* ===== 알림 hover 드롭다운 ===== */
.notif-hover { position: relative; }
.notif-pop {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  width: 300px;
  background: var(--color-canvas);
  border: 1px solid rgba(26, 18, 11, 0.08);
  border-radius: 16px;
  box-shadow: var(--shadow-lift);
  padding: 8px;
  z-index: 50;
  transform-origin: top right;
}
/* 벨과 패널 사이 hover 간격을 메워 마우스가 빠지지 않게 한다 */
.notif-pop::before {
  content: '';
  position: absolute;
  top: -10px; right: 0; left: 0;
  height: 10px;
}
.notif-pop__head {
  display: flex; align-items: center; justify-content: space-between;
  padding: 6px 8px 8px;
  font-weight: 800; font-size: 14px; color: var(--color-ink);
}
.notif-pop__count {
  min-width: 20px; height: 20px; padding: 0 6px;
  display: grid; place-items: center;
  border-radius: 9999px;
  background: var(--color-negative-deep); color: #fff;
  font-size: 11px; font-weight: 800;
}
.notif-pop__empty {
  padding: 22px 8px; text-align: center;
  color: var(--color-mute); font-size: 13px;
}
.notif-pop__list { list-style: none; margin: 0; padding: 0; }
.notif-pop__item {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: start;
  gap: 6px 10px;
  padding: 10px 8px;
  border-radius: 12px;
  cursor: pointer;
  position: relative;
  transition: background 140ms var(--ease-soft), transform 140ms var(--ease-soft);
  /* 항목별 스태거 진입 — 위에서부터 차례로 내려온다 */
  animation: notif-item-in 320ms var(--ease-spring) backwards;
  animation-delay: calc(var(--i) * 55ms);
}
.notif-pop__item:hover { background: var(--color-canvas-soft); transform: translateX(2px); }
.notif-pop__dot {
  position: absolute; left: 1px; top: 14px;
  width: 6px; height: 6px; border-radius: 50%;
  background: var(--color-negative-deep);
}
.notif-pop__text { min-width: 0; display: grid; gap: 2px; padding-left: 8px; }
.notif-pop__text strong {
  font-size: 13.5px; font-weight: 700; color: var(--color-ink);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.notif-pop__item.is-unread .notif-pop__text strong { font-weight: 900; }
.notif-pop__text small {
  font-size: 12px; color: var(--color-mute);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.notif-pop__item time { font-size: 11px; color: var(--color-mute); white-space: nowrap; }
.notif-pop__all {
  width: 100%; margin-top: 6px;
  height: 36px; border: 0; border-radius: 12px;
  background: var(--color-canvas-soft); color: var(--color-ink);
  font-weight: 700; font-size: 13px; cursor: pointer;
  transition: background 140ms var(--ease-soft);
}
.notif-pop__all:hover { background: #e7e7ea; }

@keyframes notif-item-in {
  from { opacity: 0; transform: translateY(-6px); }
  to   { opacity: 1; transform: translateY(0); }
}

/* 패널 전체 등장/퇴장 — 살짝 튕기며 내려온다 */
.notif-pop-enter-active { transition: opacity 180ms var(--ease-soft), transform 240ms var(--ease-spring); }
.notif-pop-leave-active { transition: opacity 140ms ease, transform 140ms ease; }
.notif-pop-enter-from { opacity: 0; transform: translateY(-10px) scale(0.96); }
.notif-pop-leave-to   { opacity: 0; transform: translateY(-6px) scale(0.98); }

@media (prefers-reduced-motion: reduce) {
  .btn-login-mini, .icon-btn { transition: background 120ms ease; }
  .btn-login-mini:hover, .icon-btn:hover, .icon-btn:active,
  .btn-login-mini:active { transform: none; box-shadow: none; }
  .notif-pop__item { animation: none; }
  .notif-pop-enter-active, .notif-pop-leave-active { transition: opacity 120ms ease; }
  .notif-pop-enter-from, .notif-pop-leave-to { transform: none; }
}
</style>
