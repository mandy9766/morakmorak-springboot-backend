<script setup lang="ts">
import { computed } from 'vue'
import type { ChatMessage } from '@/types/chat'

const props = defineProps<{
  message: ChatMessage
  previous?: ChatMessage | null
}>()

const location = computed(() => props.message.location)

function formatTime(value: string) {
  return new Date(value).toLocaleTimeString('ko-KR', {
    hour: '2-digit',
    minute: '2-digit',
  })
}

function dayLabel(value: string) {
  const date = new Date(value)
  const today = new Date()
  const yesterday = new Date()
  yesterday.setDate(today.getDate() - 1)
  if (date.toDateString() === today.toDateString()) return '오늘'
  if (date.toDateString() === yesterday.toDateString()) return '어제'
  return date.toLocaleDateString('ko-KR', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  })
}

function showDay(message: ChatMessage, previous?: ChatMessage | null) {
  if (!previous) return true
  return new Date(message.createdAt).toDateString() !== new Date(previous.createdAt).toDateString()
}

function mapSearchUrl() {
  const target = location.value?.address || location.value?.name || props.message.content
  return `https://map.kakao.com/link/search/${encodeURIComponent(target)}`
}

function routeUrl() {
  const target = location.value
  if (!target) return mapSearchUrl()
  return `https://map.kakao.com/link/to/${encodeURIComponent(target.name)},${target.latitude},${target.longitude}`
}
</script>

<template>
  <div v-if="showDay(message, previous)" class="msg-day">{{ dayLabel(message.createdAt) }}</div>

  <div v-if="message.messageType === 'SYSTEM'" class="msg-system">
    {{ message.content }}
  </div>

  <div v-else class="msg-row" :class="message.mine ? 'msg-row--out' : 'msg-row--in'">
    <span v-if="message.mine" class="msg-meta">{{ formatTime(message.createdAt) }}</span>
    <div
      v-if="message.messageType === 'LOCATION' && location"
      class="msg-location"
      :class="message.mine ? 'msg-location--out' : 'msg-location--in'"
    >
      <div class="msg-location__map">
        <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M20 10c0 4.8-8 11-8 11S4 14.8 4 10a8 8 0 1 1 16 0Z" />
          <circle cx="12" cy="10" r="3" />
        </svg>
      </div>
      <div class="msg-location__body">
        <strong>{{ location.name }}</strong>
        <span>{{ location.address || `${location.latitude}, ${location.longitude}` }}</span>
      </div>
      <div class="msg-location__actions">
        <a :href="mapSearchUrl()" target="_blank" rel="noreferrer">지도 열기</a>
        <a :href="routeUrl()" target="_blank" rel="noreferrer">길찾기</a>
      </div>
    </div>
    <div v-else class="msg-bubble" :class="message.mine ? 'msg-bubble--out' : 'msg-bubble--in'">
      {{ message.content }}
    </div>
    <span v-if="!message.mine" class="msg-meta">{{ formatTime(message.createdAt) }}</span>
  </div>
</template>
