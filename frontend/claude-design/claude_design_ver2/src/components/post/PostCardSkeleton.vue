<!--
  components/post/PostCardSkeleton.vue
  로딩 상태에서 노출되는 카드 placeholder.
-->
<template>
  <div class="skel-card">
    <div class="skel skel--thumb" />
    <div class="skel-body">
      <div class="skel skel--badge" />
      <div class="skel skel--title" />
      <div class="skel skel--meta" />
      <div class="skel skel--stats" />
    </div>
  </div>
</template>

<style scoped>
.skel-card {
  display: grid; grid-template-columns: 96px 1fr; gap: 14px;
  padding: 14px 20px;
  border-top: 1px solid rgba(26, 18, 11, 0.05);
}
.skel-card:first-child { border-top: 0; }
.skel {
  background: linear-gradient(90deg,
    var(--color-canvas-soft) 0%,
    #f6efdf 50%,
    var(--color-canvas-soft) 100%);
  background-size: 200% 100%;
  animation: shimmer 1.4s ease-in-out infinite;
  border-radius: 8px;
}
.skel--thumb { width: 96px; height: 96px; border-radius: 14px; }
.skel--badge { width: 80px; height: 16px; }
.skel--title { width: 90%; height: 16px; margin-top: 8px; }
.skel--meta  { width: 60%; height: 12px; margin-top: 10px; }
.skel--stats { width: 50%; height: 12px; margin-top: 10px; }
.skel-body { display: flex; flex-direction: column; }
@keyframes shimmer {
  0%   { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}
</style>
