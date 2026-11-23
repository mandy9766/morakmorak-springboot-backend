<!--
  src/components/common/BaseTabs.vue
  공용 탭 — v-model로 선택 값을 양방향 바인딩.
-->
<script setup lang="ts">
export interface TabItem {
  value: string
  label: string
}

defineProps<{
  tabs: TabItem[]
  modelValue: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
}>()
</script>

<template>
  <div class="tabs" role="tablist">
    <button
      v-for="tab in tabs"
      :key="tab.value"
      type="button"
      role="tab"
      class="tabs__item"
      :class="{ 'tabs__item--active': tab.value === modelValue }"
      :aria-selected="tab.value === modelValue"
      @click="emit('update:modelValue', tab.value)"
    >
      {{ tab.label }}
    </button>
  </div>
</template>

<style scoped>
.tabs {
  display: flex;
  gap: 8px;
  padding: 12px 20px;
  overflow-x: auto;
  scrollbar-width: none;
}

.tabs::-webkit-scrollbar {
  display: none;
}

.tabs__item {
  flex: 0 0 auto;
  border: 1px solid var(--color-line, #e8e0d6);
  background: var(--color-surface, #fff);
  color: var(--color-mute, #8a8178);
  border-radius: 999px;
  padding: 7px 16px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.tabs__item--active {
  background: var(--color-primary, #c98a4b);
  border-color: var(--color-primary, #c98a4b);
  color: #fff;
}
</style>
