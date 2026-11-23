<script setup lang="ts">
import { computed } from 'vue'
import { POST_STATUS_LABEL, type PostStatus } from '@/types/post'

const props = defineProps<{
  status: PostStatus | string
}>()

const label = computed(() => POST_STATUS_LABEL[props.status as PostStatus] ?? props.status)
const className = computed(() => {
  switch (props.status) {
    case 'OPEN': return 'b-status--open'
    case 'RESERVED': return 'b-status--reserved'
    case 'IN_TRADE': return 'b-status--in-trade'
    case 'COMPLETED': return 'b-status--completed'
    case 'CANCELED': return 'b-status--canceled'
    case 'HIDDEN':
    case 'DELETED':
      return 'b-status--completed'
    default:
      return 'b-status--open'
  }
})
</script>

<template>
  <span class="b-status" :class="className">{{ label }}</span>
</template>

<style scoped>
.b-status {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 9999px;
  font-size: 11.5px;
  font-weight: 600;
}
.b-status--open { background: #d8ecd8; color: var(--color-positive-deep); }
.b-status--reserved,
.b-status--in-trade { background: #fbe9bd; color: var(--color-warning-content); }
.b-status--completed { background: var(--color-canvas-soft); color: var(--color-mute); }
.b-status--canceled { background: #f2dede; color: var(--color-negative-darkest); }
</style>
