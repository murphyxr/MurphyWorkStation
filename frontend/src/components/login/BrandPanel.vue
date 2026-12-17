<template>
  <!-- 桌面端左栏：品牌 + 天气（FR-RSP-001，≤980px 隐藏，由 LoginView 的移动端品牌条替代） -->
  <section class="brand" aria-label="品牌与天气">
    <BrandMark />

    <h1 class="hero">
      Murphy 的<br />
      <span class="accent">个人工作站</span>
    </h1>

    <WeatherCard :weather="weather" :clock="clock" />
  </section>
</template>

<script setup>
import BrandMark from './BrandMark.vue'
import WeatherCard from './WeatherCard.vue'

defineProps({
  weather: { type: Object, default: null },
  clock: { type: Object, default: () => ({ time: '--:--', date: '--' }) }
})
</script>

<style scoped>
.brand {
  display: flex;
  flex-direction: column;
  gap: var(--sp-11);
  animation: rise var(--dur-rise) var(--ease-out) both;
}

.hero {
  margin: 0;
  font-size: var(--fs-hero);
  line-height: 1.14;
  font-weight: 700;
  letter-spacing: 0.5px;
  color: var(--text);
}

.accent {
  background: var(--hero-accent);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

@keyframes rise {
  from {
    opacity: 0;
    transform: translateY(18px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* FR-RSP-001：≤980px 隐藏左栏（含品牌标题与天气面板） */
@media (max-width: 980px) {
  .brand {
    display: none;
  }
}

/* FR-BGD-005：关闭入场动画 */
@media (prefers-reduced-motion: reduce) {
  .brand {
    animation: none;
  }
}
</style>
