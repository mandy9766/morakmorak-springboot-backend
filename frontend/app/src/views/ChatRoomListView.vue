<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { createChatRoomListSocket, useChat } from '@/composables/useChat'
import { useAuthStore } from '@/stores/auth'
import type { ChatRoom, ChatTradeType } from '@/types/chat'

type FilterMode = 'ALL' | ChatTradeType

const router = useRouter()
const chat = useChat()
const authStore = useAuthStore()
const rooms = ref<ChatRoom[]>([])
const filter = ref<FilterMode>('ALL')
const loading = ref(true)
const error = ref('')
let roomListSocket: ReturnType<typeof createChatRoomListSocket> | null = null

const filteredRooms = computed(() => {
  if (filter.value === 'ALL') return rooms.value
  return rooms.value.filter((room) => room.tradeType === filter.value)
})

const totalUnread = computed(() => rooms.value.reduce((sum, room) => sum + Number(room.unreadCount || 0), 0))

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

function stateLabel(room: ChatRoom) {
  if (room.roomStatus === 'COMPLETED' || room.tradeStatus === 'COMPLETED') return '거래완료'
  if (room.roomStatus === 'CANCELED' || room.tradeStatus === 'CANCELED') return '거래취소'
  return ''
}

function upsertRoom(updatedRoom: ChatRoom) {
  const index = rooms.value.findIndex((room) => room.chatRoomId === updatedRoom.chatRoomId)
  const nextRooms = [...rooms.value]
  if (index >= 0) {
    nextRooms.splice(index, 1)
  }
  nextRooms.unshift(updatedRoom)
  rooms.value = nextRooms
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    rooms.value = await chat.fetchRooms()
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '채팅방 목록을 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

function connectRoomListSocket() {
  roomListSocket?.close()
  if (!authStore.token || !authStore.user?.memberId) return
  roomListSocket = createChatRoomListSocket(
    authStore.user.memberId,
    authStore.token,
    upsertRoom,
  )
}

onMounted(() => {
  void load()
  connectRoomListSocket()
})
onBeforeUnmount(() => roomListSocket?.close())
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
      <div class="topbar__title">채팅{{ totalUnread ? ` (${totalUnread})` : '' }}</div>
      <button type="button" class="iconbtn" aria-label="새로고침" @click="load">
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M21 12a9 9 0 0 1-15.5 6.3L3 16" /><path d="M3 21v-5h5" />
          <path d="M3 12a9 9 0 0 1 15.5-6.3L21 8" /><path d="M21 3v5h-5" />
        </svg>
      </button>
    </header>

    <div class="chatlist__filter">
      <button class="chatlist__filter-btn" :class="{ 'chatlist__filter-btn--active': filter === 'ALL' }" @click="filter = 'ALL'">
        전체 {{ rooms.length }}
      </button>
      <button class="chatlist__filter-btn" :class="{ 'chatlist__filter-btn--active': filter === 'DONATION' }" @click="filter = 'DONATION'">
        나눔
      </button>
      <button class="chatlist__filter-btn" :class="{ 'chatlist__filter-btn--active': filter === 'AUCTION' }" @click="filter = 'AUCTION'">
        경매
      </button>
    </div>

    <div v-if="loading" class="detail-loading">불러오는 중</div>
    <div v-else-if="error" class="errorbox">
      {{ error }}<br />
      <button type="button" @click="load">다시 시도</button>
    </div>
    <div v-else-if="filteredRooms.length === 0" class="chatlist-empty">
      아직 채팅방이 없어요.<br />
      나눔에 신청하거나 경매에서 낙찰받으면 채팅이 시작돼요.
    </div>

    <section v-else class="chatlist">
      <button
        v-for="room in filteredRooms"
        :key="room.chatRoomId"
        type="button"
        class="chatroom-row"
        :class="{ 'chatroom-row--ended': room.roomStatus !== 'ACTIVE' }"
        @click="router.push({ name: 'chat-room', params: { chatRoomId: room.chatRoomId } })"
      >
        <div class="chatroom-row__thumb">
          <img v-if="room.thumbnailImageUrl" :src="room.thumbnailImageUrl" alt="" />
          <div v-else class="chatroom-row__fallback">{{ room.postTitle.slice(0, 1) }}</div>
          <div class="chatroom-row__thumb-badge" :class="room.tradeType === 'DONATION' ? 'chatroom-row__thumb-badge--donation' : 'chatroom-row__thumb-badge--auction'">
            {{ room.tradeType === 'DONATION' ? '나눔' : '경매' }}
          </div>
        </div>
        <div class="chatroom-row__body">
          <div class="chatroom-row__head">
            <div class="chatroom-row__counterpart">{{ room.counterpart.nickname }}</div>
            <span class="chatroom-row__time">{{ formatRel(room.lastMessageAt) }}</span>
          </div>
          <div class="chatroom-row__post">{{ room.postTitle }}</div>
          <div class="chatroom-row__lastmsg">
            <span v-if="stateLabel(room)" class="chatroom-row__statebadge" :class="room.roomStatus === 'CANCELED' ? 'chatroom-row__statebadge--canceled' : 'chatroom-row__statebadge--completed'">
              {{ stateLabel(room) }}
            </span>
            <span :class="{ 'chatroom-row__lastmsg--system': !room.lastMessageContent }">
              {{ room.lastMessageContent || '채팅이 시작됐어요.' }}
            </span>
          </div>
        </div>
        <div class="chatroom-row__right">
          <span v-if="room.unreadCount > 0 && room.roomStatus === 'ACTIVE'" class="chatroom-row__unread">
            {{ room.unreadCount > 99 ? '99+' : room.unreadCount }}
          </span>
        </div>
      </button>
    </section>
  </main>
</template>

<style scoped>
.chatroom-row {
  width: 100%;
  border-left: 0;
  border-right: 0;
  border-bottom: 0;
  text-align: left;
}
.chatroom-row__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.chatroom-row__fallback {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
  background: var(--color-canvas-soft);
  color: var(--color-ink);
  font-weight: 800;
}
</style>
