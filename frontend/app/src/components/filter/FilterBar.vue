<!--
  components/filter/FilterBar.vue
  거래방식 탭 (전체 / 나눔 / 경매) + 카테고리/지역 드롭다운 chip.
  - v-model:tradeType  ('' | 'DONATION' | 'AUCTION')
  - v-model:category   ('전체' 외)
  - v-model:region     ('전체' 외)
-->
<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount } from 'vue'
import type { TradeType } from '@/types/post'

const props = defineProps<{
  tradeType: TradeType | ''
  category: string
  region: string
  categories: readonly string[]
  regions: readonly string[]
}>()

const emit = defineEmits<{
  (e: 'update:tradeType', v: TradeType | ''): void
  (e: 'update:category', v: string): void
  (e: 'update:region', v: string): void
}>()

const TYPE_OPTS: { id: TradeType | ''; label: string }[] = [
  { id: '', label: '전체' },
  { id: 'DONATION', label: '나눔' },
  { id: 'AUCTION', label: '경매' },
]

/* dropdown open state */
const openMenu = ref<'category' | 'region' | null>(null)
const wrapRef = ref<HTMLElement | null>(null)

function toggle(menu: 'category' | 'region') {
  openMenu.value = openMenu.value === menu ? null : menu
}
function close() { openMenu.value = null }
function onDocClick(e: MouseEvent) {
  if (!wrapRef.value) return
  if (!wrapRef.value.contains(e.target as Node)) close()
}
onMounted(() => document.addEventListener('mousedown', onDocClick))
onBeforeUnmount(() => document.removeEventListener('mousedown', onDocClick))

function isCategoryActive() { return !!props.category && props.category !== '전체' }
function isRegionActive()   { return !!props.region   && props.region   !== '전체' }
</script>

<template>
  <div ref="wrapRef">
    <div class="type-tabs" role="tablist">
      <button
        v-for="o in TYPE_OPTS"
        :key="o.id || 'ALL'"
        type="button"
        role="tab"
        :aria-selected="props.tradeType === o.id"
        class="type-tabs__btn"
        :class="{ 'type-tabs__btn--active': props.tradeType === o.id }"
        @click="emit('update:tradeType', o.id)"
      >
        {{ o.label }}
      </button>
    </div>

    <div class="filter-row">
      <!-- 카테고리 -->
      <div style="position: relative;">
        <button
          type="button"
          class="filter-chip"
          :class="{ 'filter-chip--active': isCategoryActive() }"
          :aria-expanded="openMenu === 'category'"
          @click="toggle('category')"
        >
          <span>{{ isCategoryActive() ? props.category : '카테고리' }}</span>
          <span class="filter-chip__caret" aria-hidden="true">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
              <polyline points="6 9 12 15 18 9" />
            </svg>
          </span>
        </button>
        <div v-if="openMenu === 'category'" class="dropdown" role="menu">
          <button
            v-for="c in props.categories"
            :key="c"
            type="button"
            role="menuitem"
            class="dropdown__item"
            :class="{ 'dropdown__item--active': c === props.category }"
            @click="emit('update:category', c); close()"
          >
            <span>{{ c }}</span>
          </button>
        </div>
      </div>

      <!-- 지역 -->
      <div style="position: relative;">
        <button
          type="button"
          class="filter-chip"
          :class="{ 'filter-chip--active': isRegionActive() }"
          :aria-expanded="openMenu === 'region'"
          @click="toggle('region')"
        >
          <span>{{ isRegionActive() ? props.region : '지역' }}</span>
          <span class="filter-chip__caret" aria-hidden="true">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
              <polyline points="6 9 12 15 18 9" />
            </svg>
          </span>
        </button>
        <div v-if="openMenu === 'region'" class="dropdown" role="menu">
          <button
            v-for="r in props.regions"
            :key="r"
            type="button"
            role="menuitem"
            class="dropdown__item"
            :class="{ 'dropdown__item--active': r === props.region }"
            @click="emit('update:region', r); close()"
          >
            <span>{{ r }}</span>
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.type-tabs {
  display: inline-flex;
  background: var(--color-canvas-soft);
  border-radius: 9999px;
  padding: 4px; gap: 2px;
}
.type-tabs__btn {
  border: 0; background: transparent;
  height: 34px; padding: 0 16px;
  border-radius: 9999px;
  font-family: var(--font-body); font-weight: 600; font-size: 14px;
  color: var(--color-body); cursor: pointer;
  transition: background 120ms ease, color 120ms ease;
}
.type-tabs__btn--active { background: var(--color-ink); color: var(--color-canvas); }

.filter-row {
  display: flex; gap: 8px; flex-wrap: wrap;
  padding: 12px 0 0;
}
.filter-chip {
  height: 34px; padding: 0 12px 0 14px;
  border-radius: 9999px;
  border: 1px solid #e6dccb;
  background: var(--color-canvas);
  font-family: var(--font-body); font-weight: 500; font-size: 13px;
  color: var(--color-ink); cursor: pointer;
  display: inline-flex; align-items: center; gap: 4px;
  position: relative;
}
.filter-chip:hover { background: var(--color-canvas-soft); }
.filter-chip--active {
  background: var(--color-ink); color: var(--color-canvas); border-color: var(--color-ink);
}
.filter-chip__caret { opacity: 0.7; }

.dropdown {
  position: absolute; top: calc(100% + 6px); left: 0; z-index: 25;
  min-width: 160px;
  background: var(--color-canvas);
  border: 1px solid rgba(26, 18, 11, 0.1);
  border-radius: 14px;
  box-shadow: 0 8px 24px rgba(26, 18, 11, 0.12);
  padding: 6px;
  max-height: 280px; overflow-y: auto;
}
.dropdown__item {
  width: 100%; text-align: left; border: 0; background: transparent;
  padding: 9px 12px; border-radius: 8px;
  font-family: var(--font-body); font-size: 14px; color: var(--color-ink);
  cursor: pointer;
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
}
.dropdown__item:hover { background: var(--color-canvas-soft); }
.dropdown__item--active { font-weight: 600; }
.dropdown__item--active::after {
  content: ''; width: 14px; height: 14px;
  background: var(--color-primary); border-radius: 50%;
  flex: 0 0 14px;
}
</style>
