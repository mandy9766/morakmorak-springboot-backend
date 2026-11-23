<template>
  <RouterView />
  <BottomTabBar v-if="showBottomNav" />
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { RouterView, useRoute } from 'vue-router'
import BottomTabBar from '@/components/layout/BottomTabBar.vue'

const route = useRoute()
const showBottomNav = computed(() => !route.meta.guestOnly && !route.meta.hideBottomNav)
</script>
