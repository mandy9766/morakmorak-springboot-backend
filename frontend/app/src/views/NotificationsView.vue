<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  createNotificationSocket,
  decrementNotificationUnreadCount,
  notificationUnreadCount,
  useNotification,
} from '@/composables/useNotification'
import { useAuthStore } from '@/stores/auth'
import type { NotificationItem, NotificationType } from '@/types/notification'

type NotificationCategory = 'DONATION' | 'AUCTION' | 'TRADE' | 'CHAT' | 'REPORT'
type FilterMode = 'ALL' | 'UNREAD' | NotificationCategory

const router = useRouter()
const authStore = useAuthStore()
const api = useNotification()
const items = ref<NotificationItem[]>([])
const filter = ref<FilterMode>('ALL')
const error = ref('')
const hasMore = ref(true)
let socket: ReturnType<typeof createNotificationSocket> | null = null

const filters: { value: FilterMode; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'UNREAD', label: '안 읽음' },
  { value: 'DONATION', label: '나눔' },
  { value: 'AUCTION', label: '경매' },
  { value: 'TRADE', label: '거래' },
  { value: 'CHAT', label: '채팅' },
  { value: 'REPORT', label: '신고' },
]

const unreadCount = notificationUnreadCount
const visibleItems = computed(() => {
  if (filter.value === 'ALL') return items.value
  if (filter.value === 'UNREAD') return items.value.filter((item) => !item.read)
  return items.value.filter((item) => categoryFor(item.type) === filter.value)
})

function categoryFor(type: NotificationType): NotificationCategory {
  if (type === 'DONATION_APPLIED' || type === 'DONATION_SELECTED') return 'DONATION'
  if (
    type === 'BID_PLACED' ||
    type === 'BID_OUTBID' ||
    type === 'AUCTION_WON' ||
    type === 'BUY_NOW_CONFIRMED'
  ) return 'AUCTION'
  if (
    type === 'PAYMENT_COMPLETED' ||
    type === 'SETTLEMENT_COMPLETED' ||
    type === 'TRADE_CANCELED' ||
    type === 'THANKS_MESSAGE_RECEIVED'
  ) return 'TRADE'
  if (type === 'CHAT_NEW_MESSAGE') return 'CHAT'
  return 'REPORT'
}

function iconFor(type: NotificationType) {
  const category = categoryFor(type)
  if (category === 'DONATION') return 'D'
  if (category === 'AUCTION') return 'A'
  if (category === 'TRADE') return 'T'
  if (category === 'CHAT') return 'C'
  return 'R'
}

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

function mergeIncoming(notification: NotificationItem) {
  if (items.value.some((item) => item.notificationId === notification.notificationId)) return
  items.value = [notification, ...items.value]
  void api.unreadCount()
}

async function load(reset = false) {
  error.value = ''
  try {
    const cursor = reset || items.value.length === 0
      ? undefined
      : items.value[items.value.length - 1].notificationId
    const nextItems = await api.list(cursor, 20)
    items.value = reset ? nextItems : [...items.value, ...nextItems]
    hasMore.value = nextItems.length === 20
  } catch {
    error.value = api.error.value || '알림을 불러오지 못했어요.'
  }
}

async function markAllRead() {
  try {
    await api.markAllRead()
    items.value = items.value.map((item) => ({ ...item, read: true, readAt: item.readAt ?? new Date().toISOString() }))
  } catch {
    error.value = api.error.value || '알림을 모두 읽음 처리하지 못했어요.'
  }
}

async function openNotification(item: NotificationItem) {
  if (!item.read) {
    try {
      await api.markRead(item.notificationId)
      items.value = items.value.map((next) => (
        next.notificationId === item.notificationId
          ? { ...next, read: true, readAt: next.readAt ?? new Date().toISOString() }
          : next
      ))
      decrementNotificationUnreadCount()
    } catch {
      /* navigation can still continue */
    }
  }
  if (item.targetUrl) {
    await router.push(item.targetUrl)
  }
}

function connectSocket() {
  socket?.close()
  if (!authStore.token || !authStore.user?.memberId) return
  socket = createNotificationSocket(authStore.token, authStore.user.memberId, mergeIncoming)
}

onMounted(() => {
  void load(true)
  void api.unreadCount()
  connectSocket()
})
onBeforeUnmount(() => socket?.close())
</script>

<template>
  <main class="shell shell--notice">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">알림</div>
      <button type="button" class="notif-action" :disabled="unreadCount === 0" @click="markAllRead">
        모두 읽음
      </button>
    </header>

    <section class="notif-summary">
      <span>안 읽은 알림</span>
      <strong>{{ unreadCount }}</strong>
    </section>

    <nav class="notif-filter" aria-label="알림 필터">
      <button
        v-for="option in filters"
        :key="option.value"
        type="button"
        :class="{ 'is-active': filter === option.value }"
        @click="filter = option.value"
      >
        {{ option.label }}
      </button>
    </nav>

    <div v-if="api.loading.value && items.length === 0" class="notif-state">불러오는 중</div>
    <div v-else-if="error" class="notif-state notif-state--error">
      {{ error }}<br />
      <button type="button" @click="load(true)">다시 시도</button>
    </div>
    <div v-else-if="visibleItems.length === 0" class="notif-state">표시할 알림이 없어요.</div>
    <template v-else>
      <button
        v-for="item in visibleItems"
        :key="item.notificationId"
        type="button"
        class="notif-row"
        :class="{ 'notif-row--unread': !item.read }"
        @click="openNotification(item)"
      >
        <span v-if="!item.read" class="notif-row__dot" />
        <span class="notif-row__icon">{{ iconFor(item.type) }}</span>
        <span class="notif-row__body">
          <strong>{{ item.title }}</strong>
          <span v-if="item.content">{{ item.content }}</span>
        </span>
        <time>{{ formatRel(item.createdAt) }}</time>
      </button>

      <button v-if="hasMore && filter === 'ALL'" type="button" class="notif-more" @click="load(false)">
        더 보기
      </button>
    </template>
  </main>
</template>

<style scoped>
.notif-summary {
  margin: 14px 20px 10px;
  padding: 12px 14px;
  border: 1px solid var(--color-line, #e8e0d6);
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: var(--color-mute);
}
.notif-summary strong { color: var(--color-ink); font-size: 20px; }
.notif-action {
  border: 0;
  background: transparent;
  color: var(--color-primary);
  font-weight: 800;
  cursor: pointer;
}
.notif-action:disabled { color: var(--color-mute); cursor: default; }
.notif-filter {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding: 4px 20px 10px;
}
.notif-filter button {
  border: 1px solid var(--color-line, #e8e0d6);
  background: var(--color-canvas);
  color: var(--color-mute);
  height: 34px;
  padding: 0 12px;
  border-radius: 999px;
  white-space: nowrap;
  font-weight: 700;
  cursor: pointer;
}
.notif-filter button.is-active {
  background: var(--color-ink);
  color: #fff;
  border-color: var(--color-ink);
}
.notif-state {
  padding: 80px 20px;
  text-align: center;
  color: var(--color-mute);
}
.notif-state button, .notif-more {
  margin-top: 12px;
  border: 0;
  border-radius: 8px;
  height: 38px;
  padding: 0 16px;
  background: var(--color-primary);
  color: var(--color-on-primary);
  font-weight: 800;
  cursor: pointer;
}
.notif-state--error { color: var(--color-negative-deep); }
.notif-row {
  position: relative;
  width: calc(100% - 40px);
  margin: 0 20px;
  padding: 14px 0;
  display: grid;
  grid-template-columns: 40px minmax(0, 1fr) auto;
  gap: 12px;
  align-items: start;
  border: 0;
  border-bottom: 1px solid var(--color-line, #e8e0d6);
  background: transparent;
  color: inherit;
  text-align: left;
  cursor: pointer;
}
.notif-row__dot {
  position: absolute;
  left: -2px;
  top: 20px;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--color-negative-deep);
}
.notif-row__icon {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  background: var(--color-canvas-soft);
  color: var(--color-primary);
  font-weight: 900;
}
.notif-row__body {
  min-width: 0;
  display: grid;
  gap: 4px;
}
.notif-row__body strong { font-size: 15px; color: var(--color-ink); }
.notif-row__body span {
  color: var(--color-mute);
  font-size: 13px;
  line-height: 1.45;
  overflow-wrap: anywhere;
}
.notif-row time {
  color: var(--color-mute);
  font-size: 12px;
  white-space: nowrap;
}
.notif-row--unread .notif-row__body strong { font-weight: 900; }
.notif-more {
  display: block;
  margin: 16px auto 32px;
}
</style>
