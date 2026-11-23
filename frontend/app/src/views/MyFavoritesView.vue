<!--
  src/views/MyFavoritesView.vue
  내 찜 목록 — GET /api/members/me/favorites.
-->
<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import BaseTabs from '@/components/common/BaseTabs.vue'
import Pagination from '@/components/common/Pagination.vue'
import PostCard from '@/components/post/PostCard.vue'
import { useFavorites } from '@/composables/useFavorites'
import { useAuthStore } from '@/stores/auth'
import { usePostStore } from '@/stores/postStore'
import type { Post, TradeType } from '@/types/post'

type TabValue = 'ALL' | TradeType

const router = useRouter()
const authStore = useAuthStore()
const postStore = usePostStore()
const favorites = useFavorites()

const tab = ref<TabValue>('ALL')
const posts = ref<Post[]>([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const error = ref('')

const tabs = [
  { value: 'ALL', label: '전체' },
  { value: 'DONATION', label: '나눔' },
  { value: 'AUCTION', label: '경매' },
]

const tradeType = computed(() => tab.value === 'ALL' ? '' : tab.value)

async function load(nextPage = 0) {
  error.value = ''
  try {
    const result = await favorites.fetchFavorites({ page: nextPage, size: 10, tradeType: tradeType.value })
    posts.value = result.content
    page.value = result.page
    totalPages.value = result.totalPages
    totalElements.value = result.totalElements
    postStore.setFavoriteIds(result.content.map((post) => post.postId))
  } catch (e) {
    error.value = e instanceof HttpError ? e.message : '찜 목록을 불러오지 못했어요.'
  }
}

async function toggleFavorite(post: Post) {
  if (!authStore.isAuthenticated) {
    router.push({ name: 'login', query: { redirect: '/me/favorites' } })
    return
  }
  try {
    await postStore.toggleFavorite(post.postId)
    await load(page.value)
  } catch (e) {
    error.value = e instanceof Error ? e.message : '찜 처리에 실패했어요.'
  }
}

watch(tab, () => load(0))
onMounted(() => load(0))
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
      <div class="topbar__title">찜한 글</div>
      <div class="iconbtn__group" />
    </header>

    <BaseTabs v-model="tab" :tabs="tabs" />

    <div v-if="favorites.loading && posts.length === 0" class="state">불러오는 중</div>
    <div v-else-if="error" class="state state--error">
      {{ error }}<br />
      <button type="button" @click="load(page)">다시 시도</button>
    </div>
    <div v-else-if="posts.length === 0" class="state">아직 찜한 글이 없어요.</div>

    <template v-else>
      <section class="post-list">
        <PostCard
          v-for="post in posts"
          :key="post.postId"
          :post="post"
          :is-favorite="postStore.isFavorite(post.postId)"
          @toggle-favorite="toggleFavorite"
        />
      </section>
      <Pagination :page="page" :total-pages="totalPages" @change="load" />
    </template>
  </main>
</template>

<style scoped>
.state { padding: 80px 20px; text-align: center; color: var(--color-mute); }
.state--error button { margin-top: 10px; }
</style>
