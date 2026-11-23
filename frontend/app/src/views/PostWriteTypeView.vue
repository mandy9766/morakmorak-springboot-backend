<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <main class="shell shell--write">
    <header class="topbar">
      <button type="button" class="iconbtn" aria-label="뒤로" @click="router.back()">
        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="m15 18-6-6 6-6" />
        </svg>
      </button>
      <div class="topbar__title">글쓰기</div>
      <span />
    </header>

    <section class="choose-hero">
      <div class="choose-hero__eyebrow">거래 방식</div>
      <h1 class="choose-hero__title">어떤 방식으로 올릴까요?</h1>
      <p class="choose-hero__sub">나눔은 무료로, 경매는 마감 시간과 가격을 정해서 등록해요.</p>
    </section>

    <section class="choose-cards">
      <button type="button" class="choose-card choose-card--donation" @click="router.push({ name: 'post-write-donation' })">
        <span class="choose-card__icon">
          <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M20 12v10H4V12" /><path d="M2 7h20v5H2z" /><path d="M12 22V7" />
            <path d="M12 7H7.5a2.5 2.5 0 1 1 0-5C11 2 12 7 12 7z" />
            <path d="M12 7h4.5a2.5 2.5 0 1 0 0-5C13 2 12 7 12 7z" />
          </svg>
        </span>
        <span class="choose-card__body">
          <span class="choose-card__title">나눔 글</span>
          <span class="choose-card__desc">무료로 필요한 이웃에게 물건을 나눠요.</span>
        </span>
        <span class="choose-card__arrow">›</span>
      </button>

      <button type="button" class="choose-card choose-card--auction" @click="router.push({ name: 'post-write-auction' })">
        <span class="choose-card__icon">
          <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="m14 13-7.5 7.5a2.1 2.1 0 0 1-3-3L11 10" />
            <path d="m16 16 6-6" /><path d="m8 8 6-6" />
            <path d="m9 7 8 8" /><path d="m21 11-8-8" />
          </svg>
        </span>
        <span class="choose-card__body">
          <span class="choose-card__title">경매 글</span>
          <span class="choose-card__desc">시작가와 마감 시간을 정해서 입찰을 받아요.</span>
        </span>
        <span class="choose-card__arrow">›</span>
      </button>
    </section>
  </main>
</template>
