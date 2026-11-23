<script setup lang="ts">
defineProps<{
  label: string
  value?: number | null
  sub?: string
  accent?: boolean
}>()

function formatPrice(value?: number | null): string {
  if (value == null) return '-'
  return `${value.toLocaleString('ko-KR')}원`
}
</script>

<template>
  <div class="price-tile" :class="{ 'price-tile--accent': accent }">
    <div class="price-tile__label">{{ label }}</div>
    <div class="price-tile__value">{{ formatPrice(value) }}</div>
    <div v-if="sub" class="price-tile__sub">{{ sub }}</div>
  </div>
</template>
