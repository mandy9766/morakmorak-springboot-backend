<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ChatBubble from '@/components/chat/ChatBubble.vue'
import ChatComposer from '@/components/chat/ChatComposer.vue'
import LocationShareModal from '@/components/chat/LocationShareModal.vue'
import { createChatSocket, useChat } from '@/composables/useChat'
import { useDonation } from '@/composables/useDonation'
import { useAuthStore } from '@/stores/auth'
import { HttpError } from '@/types/auth'
import type { ChatLocation, ChatMessage, ChatRoom } from '@/types/chat'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const chat = useChat()
const donation = useDonation()

const MESSAGE_PAGE_SIZE = 30

const room = ref<ChatRoom | null>(null)
const messages = ref<ChatMessage[]>([])
const loading = ref(true)
const error = ref('')
const sending = ref(false)
const completingDonation = ref(false)
const loadingOlder = ref(false)
const hasOlderMessages = ref(false)
const locationPickerOpen = ref(false)
const socketStatus = ref<'connecting' | 'connected' | 'closed' | 'error'>('connecting')
const scrollEl = ref<HTMLElement | null>(null)
let socket: ReturnType<typeof createChatSocket> | null = null

const chatRoomId = computed(() => Number(route.params.chatRoomId))
const locked = computed(() => room.value?.roomStatus !== 'ACTIVE')
const oldestMessageId = computed(() => messages.value[0]?.messageId)
const canConfirmPurchase = computed(() =>
  room.value?.tradeType === 'AUCTION' &&
  room.value?.myRole === 'BUYER' &&
  room.value?.roomStatus === 'ACTIVE' &&
  room.value?.tradeStatus === 'IN_TRADE'
)
const canCompleteDonation = computed(() =>
  room.value?.tradeType === 'DONATION' &&
  room.value?.myRole === 'BUYER' &&
  room.value?.roomStatus === 'ACTIVE' &&
  room.value?.tradeStatus === 'IN_TRADE'
)

function formatTemperature(value?: number | null) {
  return `${Number(value ?? 36.5).toFixed(1)}°C`
}

function formatPrice(value?: number | null) {
  if (!value) return '나눔'
  return `${Number(value).toLocaleString('ko-KR')}원`
}

function afterFrame() {
  return new Promise<void>((resolve) => {
    requestAnimationFrame(() => resolve())
  })
}

async function scrollToBottom(behavior: ScrollBehavior = 'auto') {
  await nextTick()
  await afterFrame()
  if (!scrollEl.value) return
  scrollEl.value.scrollTo({
    top: scrollEl.value.scrollHeight,
    behavior,
  })
}

async function scrollToFirstLoadedMessage() {
  await nextTick()
  await afterFrame()
  if (!scrollEl.value) return
  scrollEl.value.scrollTop = 0
}

async function keepScrollPosition(previousScrollHeight: number) {
  await nextTick()
  await afterFrame()
  if (!scrollEl.value) return
  scrollEl.value.scrollTop += scrollEl.value.scrollHeight - previousScrollHeight
}

async function markLatestRead() {
  const latest = messages.value[messages.value.length - 1]
  if (!latest) return
  await chat.markRead(chatRoomId.value, latest.messageId)
}

async function probeOlderMessages() {
  if (!oldestMessageId.value) {
    hasOlderMessages.value = false
    return
  }
  try {
    const older = await chat.fetchMessages(chatRoomId.value, oldestMessageId.value, 1)
    hasOlderMessages.value = older.length > 0
  } catch {
    hasOlderMessages.value = false
  }
}

async function prependOlder() {
  if (!oldestMessageId.value || !hasOlderMessages.value || loadingOlder.value) return
  loadingOlder.value = true
  const previousScrollHeight = scrollEl.value?.scrollHeight ?? 0
  try {
    const older = await chat.fetchMessages(chatRoomId.value, oldestMessageId.value, MESSAGE_PAGE_SIZE + 1)
    if (older.length === 0) {
      hasOlderMessages.value = false
      return
    }
    hasOlderMessages.value = older.length > MESSAGE_PAGE_SIZE
    const visibleOlder = hasOlderMessages.value ? older.slice(1) : older
    messages.value = [...visibleOlder.map(normalizeMessage), ...messages.value]
    await keepScrollPosition(previousScrollHeight)
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '이전 메시지를 불러오지 못했어요.'
  } finally {
    loadingOlder.value = false
  }
}

function normalizeMessage(message: ChatMessage): ChatMessage {
  return {
    ...message,
    mine: message.senderId === authStore.user?.memberId,
  }
}

function appendMessage(message: ChatMessage) {
  const normalized = normalizeMessage(message)
  if (messages.value.some((item) => item.messageId === normalized.messageId)) return
  messages.value.push(normalized)
  void scrollToBottom(normalized.mine ? 'smooth' : 'auto')
  void markLatestRead()
}

function goToTradeComplete() {
  if (!room.value) return
  router.push({
    name: 'trade-complete',
    params: { tradeId: String(room.value.tradeId) },
    query: { postId: String(room.value.postId) },
  })
}

function goToThanksMessage() {
  if (!room.value) return
  router.push({
    name: 'trade-thanks',
    params: { tradeId: String(room.value.tradeId) },
  })
}

async function completeDonationAndGoThanks() {
  if (!room.value || completingDonation.value) return
  if (!window.confirm('나눔 거래를 완료하고 감사 메시지를 남길까요?')) return
  completingDonation.value = true
  error.value = ''
  try {
    await donation.completeDonation(room.value.postId)
    goToThanksMessage()
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '나눔 완료 처리에 실패했어요.'
  } finally {
    completingDonation.value = false
  }
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [detail, initialMessages] = await Promise.all([
      chat.fetchRoom(chatRoomId.value),
      chat.fetchMessages(chatRoomId.value, undefined, MESSAGE_PAGE_SIZE, true),
    ])
    room.value = detail
    messages.value = initialMessages.map(normalizeMessage)
    await probeOlderMessages()
    loading.value = false
    if (detail.unreadCount > 0) {
      await scrollToFirstLoadedMessage()
    } else {
      await scrollToBottom()
    }
    await markLatestRead()
    connect()
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '채팅방을 불러오지 못했어요.'
    loading.value = false
  }
}

function connect() {
  socket?.close()
  if (!authStore.token) return
  socketStatus.value = 'connecting'
  socket = createChatSocket(chatRoomId.value, authStore.token, appendMessage, (status) => {
    socketStatus.value = status
  })
}

async function send(content: string) {
  sending.value = true
  error.value = ''
  try {
    if (socketStatus.value !== 'connected') {
      throw new Error('socket-not-ready')
    }
    const sent = socket?.send(content)
    if (!sent) {
      throw new Error('socket-disconnected')
    }
  } catch {
    error.value = '연결이 끊겼어요. 잠시 후 다시 시도해 주세요.'
  } finally {
    sending.value = false
  }
}

async function sendLocation(location: ChatLocation) {
  sending.value = true
  error.value = ''
  try {
    if (socketStatus.value !== 'connected') {
      throw new Error('socket-not-ready')
    }
    const sent = socket?.send({
      content: location.name,
      messageType: 'LOCATION',
      location,
    })
    if (!sent) {
      throw new Error('socket-disconnected')
    }
    locationPickerOpen.value = false
  } catch {
    error.value = '연결이 끊겼어요. 잠시 후 다시 시도해 주세요.'
  } finally {
    sending.value = false
  }
}

onMounted(load)
onBeforeUnmount(() => socket?.close())
</script>

<template>
  <main class="chatroom-shell">
    <template v-if="loading">
      <div class="detail-loading">불러오는 중</div>
    </template>

    <template v-else-if="error && !room">
      <div class="errorbox">
        {{ error }}<br />
        <button type="button" @click="load">다시 시도</button>
      </div>
    </template>

    <template v-else-if="room">
      <header class="chatroom-topbar">
        <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
            <path d="m15 18-6-6 6-6" />
          </svg>
        </button>
        <div class="chatroom-topbar__title">
          <div class="chatroom-topbar__avatar">{{ room.counterpart.nickname.slice(0, 1) }}</div>
          <div class="chatroom-topbar__name">
            <strong>{{ room.counterpart.nickname }}</strong>
            <span>매너 {{ formatTemperature(room.counterpart.temperature) }}</span>
          </div>
        </div>
        <button type="button" class="iconbtn" aria-label="새로고침" @click="load">
          <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M21 12a9 9 0 0 1-15.5 6.3L3 16" /><path d="M3 21v-5h5" />
            <path d="M3 12a9 9 0 0 1 15.5-6.3L21 8" /><path d="M21 3v5h-5" />
          </svg>
        </button>
      </header>

      <button type="button" class="chat-post-strip" @click="router.push({ name: 'post-detail', params: { postId: room.postId } })">
        <div class="chat-post-strip__thumb">
          <img v-if="room.thumbnailImageUrl" :src="room.thumbnailImageUrl" alt="" />
          <span v-else>{{ room.postTitle.slice(0, 1) }}</span>
        </div>
        <div class="chat-post-strip__body">
          <div class="chat-post-strip__title">{{ room.postTitle }}</div>
          <div class="chat-post-strip__price">{{ room.tradeType === 'DONATION' ? '나눔' : formatPrice(room.finalPrice) }}</div>
        </div>
        <span class="chat-post-strip__arrow">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
            <path d="m9 18 6-6-6-6" />
          </svg>
        </span>
      </button>

      <div class="trade-state">
        <div class="trade-state__info">
          <div class="trade-state__label">{{ room.tradeType === 'DONATION' ? '나눔 거래' : '경매 거래' }}</div>
          <div class="trade-state__title">
            {{ room.roomStatus === 'ACTIVE' ? '거래 진행 중' : room.roomStatus === 'COMPLETED' ? '거래 완료' : '거래 종료' }}
          </div>
          <div class="trade-state__sub">
            {{ socketStatus === 'connected' ? '실시간으로 연결됐어요' : '메시지를 불러왔어요' }}
          </div>
        </div>
        <button
          v-if="canConfirmPurchase"
          type="button"
          class="trade-state__confirm"
          @click="goToTradeComplete"
        >
          구매 확인
        </button>
        <button
          v-if="canCompleteDonation"
          type="button"
          class="trade-state__confirm"
          :disabled="completingDonation"
          @click="completeDonationAndGoThanks"
        >
          {{ completingDonation ? '완료 중' : '거래 완료' }}
        </button>
      </div>

      <section ref="scrollEl" class="chat-scroll">
        <button
          v-if="hasOlderMessages"
          type="button"
          class="chat-load-more"
          :disabled="loadingOlder"
          @click="prependOlder"
        >
          {{ loadingOlder ? '불러오는 중' : '이전 메시지' }}
        </button>
        <ChatBubble
          v-for="(message, index) in messages"
          :key="message.messageId"
          :message="message"
          :previous="messages[index - 1]"
        />
      </section>

      <p v-if="error" class="chat-error">{{ error }}</p>
      <ChatComposer
        :locked="locked"
        :sending="sending"
        :disabled="socketStatus !== 'connected'"
        @send="send"
        @pick-location="locationPickerOpen = true"
      />
      <LocationShareModal
        v-if="locationPickerOpen"
        @close="locationPickerOpen = false"
        @select="sendLocation"
      />
    </template>
  </main>
</template>

<style scoped>
.chat-post-strip {
  width: 100%;
  border: 0;
  text-align: left;
}
.chat-post-strip__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: inherit;
}
.chat-post-strip__thumb span {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
  background: var(--color-canvas-soft);
  color: var(--color-ink);
  font-weight: 800;
}
.chat-load-more {
  align-self: center;
  border: 0;
  border-radius: 9999px;
  padding: 6px 12px;
  background: var(--color-canvas-soft);
  color: var(--color-body);
  font-size: 12px;
  cursor: pointer;
}
.chat-error {
  margin: 0;
  padding: 8px 14px;
  color: var(--color-negative-darkest);
  font-size: 12px;
  text-align: center;
  background: rgba(232, 168, 168, 0.14);
}
.trade-state {
  display: flex;
  align-items: center;
  gap: 12px;
}
.trade-state__confirm {
  margin-left: auto;
  border: 0;
  border-radius: 9999px;
  padding: 8px 16px;
  color: #fff;
  background: var(--color-primary, #c98a4b);
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
  cursor: pointer;
}
</style>
