<script setup lang="ts">
import { computed } from 'vue'
import { TRADE_TYPE_LABEL, type TradeType } from '@/types/post'

const props = defineProps<{
  tradeType: TradeType
}>()

const isAuction = computed(() => props.tradeType === 'AUCTION')
</script>

<template>
  <span class="b-trade" :class="isAuction ? 'b-trade--auction' : 'b-trade--donation'">
    {{ TRADE_TYPE_LABEL[tradeType] }}
  </span>
</template>

<style scoped>
.b-trade {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 22px;
  padding: 0 8px;
  border-radius: 9999px;
  font-size: 11.5px;
  font-weight: 700;
}
.b-trade--donation {
  background: var(--color-primary);
  color: var(--color-on-primary);
}
.b-trade--auction {
  background: var(--color-ink);
  color: var(--color-canvas);
}
</style>
