<script setup lang="ts">
import { computed, ref } from 'vue'
import { POST_STATUS_LABEL, type PostImage, type PostStatus } from '@/types/post'
import { mediaUrl } from '@/utils/media'

const props = defineProps<{
  images: PostImage[]
  status?: PostStatus | string
  title?: string
}>()

const index = ref(0)
const safeImages = computed(() => props.images ?? [])
const hasImages = computed(() => safeImages.value.length > 0)
const isUnavailable = computed(() => props.status && props.status !== 'OPEN')
const statusLabel = computed(() => {
  if (!props.status) return ''
  return POST_STATUS_LABEL[props.status as PostStatus] ?? props.status
})

function prev() {
  index.value = Math.max(0, index.value - 1)
}

function next() {
  index.value = Math.min(safeImages.value.length - 1, index.value + 1)
}
</script>

<template>
  <section class="gallery">
    <div v-if="hasImages" class="gallery__track" :style="{ transform: `translateX(-${index * 100}%)` }">
      <div v-for="image in safeImages" :key="image.imageId" class="gallery__slide">
        <img :src="mediaUrl(image.imageUrl)" :alt="image.originalFileName || title || '게시글 이미지'" />
      </div>
    </div>
    <div v-else class="gallery__empty" aria-hidden="true" />

    <div v-if="isUnavailable" class="gallery__status-overlay">
      <span>{{ statusLabel }}</span>
    </div>

    <button
      v-if="safeImages.length > 1"
      type="button"
      class="gallery__arrow gallery__arrow--left"
      :disabled="index === 0"
      aria-label="이전 이미지"
      @click="prev"
    >
      ‹
    </button>
    <button
      v-if="safeImages.length > 1"
      type="button"
      class="gallery__arrow gallery__arrow--right"
      :disabled="index === safeImages.length - 1"
      aria-label="다음 이미지"
      @click="next"
    >
      ›
    </button>

    <div v-if="safeImages.length > 1" class="gallery__indicator">
      {{ index + 1 }} / {{ safeImages.length }}
    </div>
    <div v-if="safeImages.length > 1" class="gallery__dots">
      <span
        v-for="(_, dotIndex) in safeImages"
        :key="dotIndex"
        class="gallery__dot"
        :class="{ 'gallery__dot--active': dotIndex === index }"
      />
    </div>
  </section>
</template>

<style scoped>
.gallery__slide img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.gallery__empty {
  width: 100%;
  height: 100%;
  background: linear-gradient(135deg, var(--color-canvas-soft), var(--color-primary-pale));
}
.gallery__arrow {
  font-size: 26px;
  line-height: 1;
}
</style>
