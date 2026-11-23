<!--
  components/filter/SearchBar.vue
  키워드 검색 인풋 — 둥근 pill 모양.
  - v-model 로 값 바인딩
  - Enter 키 또는 X 클리어 버튼 지원
-->
<script setup lang="ts">
const props = defineProps<{
  modelValue: string
  placeholder?: string
}>()
const emit = defineEmits<{
  (e: 'update:modelValue', v: string): void
  (e: 'submit'): void
}>()

function onInput(e: Event) {
  emit('update:modelValue', (e.target as HTMLInputElement).value)
}
function clear() {
  emit('update:modelValue', '')
}
</script>

<template>
  <div class="search-input-wrap">
    <span class="search-icon" aria-hidden="true">
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <circle cx="11" cy="11" r="8" />
        <line x1="21" y1="21" x2="16.65" y2="16.65" />
      </svg>
    </span>
    <input
      type="search"
      class="search-input"
      :value="props.modelValue"
      :placeholder="props.placeholder ?? '찾는 물건을 검색해 보세요'"
      enterkeyhint="search"
      @input="onInput"
      @keydown.enter="emit('submit')"
    />
    <button v-if="props.modelValue" type="button" class="search-clear"
            aria-label="검색어 지우기" @click="clear">
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
        <line x1="18" y1="6" x2="6" y2="18" />
        <line x1="6" y1="6" x2="18" y2="18" />
      </svg>
    </button>
  </div>
</template>

<style scoped>
.search-input-wrap { position: relative; }
.search-input {
  width: 100%; height: 44px;
  padding: 0 14px 0 42px;
  border-radius: 9999px;
  border: 1px solid #e6dccb;
  background: var(--color-canvas-soft);
  font-size: 15px; font-family: var(--font-body); color: var(--color-ink);
  outline: none;
  transition: border-color 120ms ease, background 120ms ease;
}
.search-input::placeholder { color: var(--color-mute); }
.search-input:focus { border-color: var(--color-ink); background: var(--color-canvas); }
.search-icon {
  position: absolute; left: 14px; top: 50%; transform: translateY(-50%);
  color: var(--color-mute); pointer-events: none;
}
.search-clear {
  position: absolute; right: 8px; top: 50%; transform: translateY(-50%);
  width: 28px; height: 28px; border: 0; background: transparent;
  border-radius: 50%; color: var(--color-mute); cursor: pointer;
  display: grid; place-items: center;
}
.search-clear:hover { background: rgba(26, 18, 11, 0.06); color: var(--color-ink); }
</style>
