<script setup lang="ts">
import { ref } from 'vue'

const props = defineProps<{
  locked?: boolean
  sending?: boolean
  disabled?: boolean
}>()

const emit = defineEmits<{
  send: [content: string]
  pickLocation: []
}>()

const content = ref('')
const composing = ref(false)

function submit() {
  if (props.sending || props.disabled || props.locked) return
  const value = content.value.trim()
  if (!value) return
  emit('send', value)
  content.value = ''
}

function handleEnter(event: KeyboardEvent) {
  if (composing.value || event.isComposing) return
  event.preventDefault()
  submit()
}
</script>

<template>
  <div v-if="locked" class="chat-composer--locked">
    <strong>종료된 채팅방</strong>에서는 메시지를 보낼 수 없어요.
  </div>
  <form v-else class="chat-composer" @submit.prevent="submit">
    <button type="button" class="chat-composer__attach" aria-label="장소 공유" :disabled="sending || disabled" @click="emit('pickLocation')">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round">
        <path d="M20 10c0 4.8-8 11-8 11S4 14.8 4 10a8 8 0 1 1 16 0Z" />
        <circle cx="12" cy="10" r="3" />
      </svg>
    </button>
    <textarea
      v-model="content"
      class="chat-composer__input"
      rows="1"
      maxlength="1000"
      placeholder="메시지 보내기"
      @compositionstart="composing = true"
      @compositionend="composing = false"
      @keydown.enter.exact="handleEnter"
    />
    <button type="submit" class="chat-composer__send" :disabled="sending || disabled || !content.trim()" aria-label="보내기">
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <path d="m22 2-7 20-4-9-9-4Z" /><path d="M22 2 11 13" />
      </svg>
    </button>
  </form>
</template>
