<!--
  src/components/common/Pagination.vue
  공용 페이지네이션 — 백엔드 PageResponse(page 0-base, totalPages) 기준.
-->
<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  page: number
  totalPages: number
}>()

const emit = defineEmits<{
  (e: 'change', page: number): void
}>()

const pages = computed<number[]>(() => {
  const total = Math.max(1, props.totalPages)
  const start = Math.max(0, Math.min(props.page - 2, total - 5))
  const end = Math.min(total, start + 5)
  return Array.from({ length: end - start }, (_, i) => start + i)
})

function go(page: number) {
  if (page < 0 || page >= props.totalPages || page === props.page) return
  emit('change', page)
}
</script>

<template>
  <nav v-if="totalPages > 1" class="paging" aria-label="페이지">
    <button type="button" class="paging__btn" :disabled="page === 0" @click="go(page - 1)">이전</button>
    <button
      v-for="p in pages"
      :key="p"
      type="button"
      class="paging__num"
      :class="{ 'paging__num--active': p === page }"
      @click="go(p)"
    >
      {{ p + 1 }}
    </button>
    <button type="button" class="paging__btn" :disabled="page >= totalPages - 1" @click="go(page + 1)">다음</button>
  </nav>
</template>

<style scoped>
.paging {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 6px;
  padding: 16px 0 24px;
}

.paging__btn,
.paging__num {
  border: 1px solid var(--color-line, #e8e0d6);
  background: var(--color-surface, #fff);
  color: var(--color-ink, #3d362e);
  border-radius: 10px;
  min-width: 34px;
  height: 34px;
  padding: 0 10px;
  font-size: 13px;
  cursor: pointer;
}

.paging__btn:disabled {
  opacity: 0.4;
  cursor: default;
}

.paging__num--active {
  background: var(--color-primary, #c98a4b);
  border-color: var(--color-primary, #c98a4b);
  color: #fff;
  font-weight: 700;
}
</style>
