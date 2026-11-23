<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BaseTabs from '@/components/common/BaseTabs.vue'
import PostCard from '@/components/post/PostCard.vue'
import { useMyPageLists } from '@/composables/useMyPageLists'
import type { MyPost, MyPostStatusFilter, MyPostTypeFilter } from '@/types/mypageLists'

const route = useRoute()
const router = useRouter()
const api = useMyPageLists()
const status = ref<MyPostStatusFilter>('')
const posts = ref<MyPost[]>([])
const error = ref('')

const typeFilter = computed<MyPostTypeFilter>(() => {
  const t = route.query.type
  if (t === 'DONATION' || t === 'AUCTION') return t
  return ''
})
const pageTitle = computed(() => {
  if (typeFilter.value === 'DONATION') return '나눔 관리'
  if (typeFilter.value === 'AUCTION') return '경매 관리'
  return '내 게시글'
})
const filteredPosts = computed(() => {
  if (!typeFilter.value) return posts.value
  return posts.value.filter(p => p.tradeType === typeFilter.value)
})

const tabs = [
  { value: '', label: '전체' },
  { value: 'OPEN', label: '거래가능' },
  { value: 'IN_TRADE', label: '거래중' },
  { value: 'COMPLETED', label: '완료' },
  { value: 'CANCELED', label: '취소' },
]

async function load() {
  error.value = ''
  try {
    const result = await api.fetchMyPosts(0, status.value, '', 100)
    posts.value = result.content
  } catch {
    error.value = api.error.value || '내 게시글을 불러오지 못했어요.'
  }
}

watch(status, () => load())
onMounted(() => load())
</script>

<template>
  <main class="shell">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">{{ pageTitle }}</div>
      <div class="iconbtn__group" />
    </header>

    <BaseTabs v-model="status" :tabs="tabs" />
    <div v-if="api.loading.value && filteredPosts.length === 0" class="state">불러오는 중</div>
    <div v-else-if="error" class="state state--error">{{ error }}<br /><button type="button" @click="load()">다시 시도</button></div>
    <div v-else-if="filteredPosts.length === 0" class="state">등록한 글이 없어요.</div>
    <section v-else class="post-list">
      <PostCard v-for="post in filteredPosts" :key="post.postId" :post="post" :is-favorite="false" @toggle-favorite="() => undefined" />
    </section>
  </main>
</template>

<style scoped>
.state { padding: 80px 20px; text-align: center; color: var(--color-mute); }
.state--error button { margin-top: 10px; }
</style>
