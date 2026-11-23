<!--
  components/post/SortTab.vue
  정렬 탭 (가로 스크롤). 나눔/경매 섹션에서 공통으로 사용.
-->
<script setup lang="ts" generic="T extends string">
interface Option {
  id: T
  label: string
}

const props = defineProps<{
  modelValue: T
  options: Option[]
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: T): void
}>()
</script>

<template>
  <div class="sort-tabs" role="tablist">
    <button
      v-for="o in props.options"
      :key="o.id"
      type="button"
      role="tab"
      :aria-selected="props.modelValue === o.id"
      class="sort-tab"
      :class="{ 'sort-tab--active': props.modelValue === o.id }"
      @click="emit('update:modelValue', o.id)"
    >
      {{ o.label }}
    </button>
  </div>
</template>

<style scoped>
.sort-tabs {
  display: flex; gap: 4px;
  padding: 0 20px 12px;
  overflow-x: auto; scrollbar-width: none;
}
.sort-tabs::-webkit-scrollbar { display: none; }
.sort-tab {
  border: 0; background: transparent;
  padding: 6px 10px; border-radius: 8px;
  font-family: var(--font-body); font-weight: 500; font-size: 13.5px;
  color: var(--color-body); cursor: pointer; white-space: nowrap;
  transition: background 120ms ease, color 120ms ease;
}
.sort-tab--active {
  color: var(--color-ink); font-weight: 700;
  background: var(--color-canvas-soft);
}
</style>
