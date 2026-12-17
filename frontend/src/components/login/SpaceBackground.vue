<template>
  <!-- FR-BGD-001：5 层背景叠加，全部 pointer-events: none -->
  <div class="space-background" aria-hidden="true">
    <!-- 层 1 · 深空渐变底（含地平线雾光，同属大气层） -->
    <div class="space"></div>
    <div class="horizon"></div>

    <!-- 层 2 · 尘埃云 ×2 -->
    <div class="dust d1"></div>
    <div class="dust d2"></div>

    <!-- 层 3 · 银河带（主带 + 核线） -->
    <div class="milky"></div>
    <div class="milky is-core"></div>

    <!-- 层 4 · 星点与流星 -->
    <canvas ref="canvasRef" class="stars"></canvas>

    <!-- 层 5 · 光标光晕 -->
    <div ref="glowRef" class="cursor-glow"></div>
  </div>
</template>

<script setup>
/**
 * 宇宙背景（FR-BGD-001）
 * 静态 5 层由 CSS 承担，星场 / 流星 / 光标交互由 useStarfield 驱动。
 */
import { ref } from 'vue'
import { useStarfield } from '../../composables/useStarfield'

const canvasRef = ref(null)
const glowRef = ref(null)

useStarfield({ canvasRef, glowRef })
</script>

<style scoped>
.space-background {
  position: fixed;
  inset: 0;
  z-index: var(--z-space);
  overflow: hidden;
  pointer-events: none;
}

/* ---------------- 层 1 · 深空 + 地平线 ---------------- */

.space {
  position: fixed;
  inset: 0;
  z-index: var(--z-space);
  pointer-events: none;
  background: var(--space-gradient);
}

.horizon {
  position: fixed;
  left: -20%;
  right: -20%;
  bottom: -22vh;
  height: 52vh;
  z-index: var(--z-space);
  pointer-events: none;
  border-radius: 50% 50% 0 0 / 100% 100% 0 0;
  background: var(--horizon-glow);
  filter: blur(6px);
}

/* ---------------- 层 2 · 尘埃云（附录 B.3） ---------------- */

.dust {
  position: fixed;
  z-index: var(--z-space);
  pointer-events: none;
  border-radius: 50%;
  filter: blur(90px);
  opacity: 0.5;
  mix-blend-mode: screen;
}

.dust.d1 {
  width: 44vw;
  height: 30vw;
  left: 4vw;
  top: 6vh;
  background: var(--dust-1-gradient);
  animation: drift-1 var(--dur-drift-1) ease-in-out infinite alternate,
    breathe var(--dur-breathe) ease-in-out infinite;
}

.dust.d2 {
  width: 38vw;
  height: 26vw;
  right: -2vw;
  bottom: 8vh;
  background: var(--dust-2-gradient);
  animation: drift-2 var(--dur-drift-2) ease-in-out infinite alternate,
    breathe var(--dur-breathe) ease-in-out infinite;
}

@keyframes breathe {
  0%,
  100% {
    opacity: 0.42;
  }
  50% {
    opacity: 0.62;
  }
}

@keyframes drift-1 {
  from {
    transform: translate3d(0, 0, 0) scale(1);
  }
  to {
    transform: translate3d(3vw, 2vh, 0) scale(1.1);
  }
}

@keyframes drift-2 {
  from {
    transform: translate3d(0, 0, 0) scale(1.06);
  }
  to {
    transform: translate3d(-4vw, -2vh, 0) scale(0.96);
  }
}

/* ---------------- 层 3 · 银河带（附录 B.2） ---------------- */

.milky {
  position: fixed;
  z-index: var(--z-space);
  pointer-events: none;
  left: -25%;
  right: -25%;
  top: 46%;
  height: 34vh;
  transform: rotate(-17deg) translateY(-50%);
  background: var(--milky-main-gradient);
  filter: blur(34px);
  animation: band-drift var(--dur-band) ease-in-out infinite alternate;
}

.milky.is-core {
  top: 47%;
  height: 9vh;
  background: var(--milky-core-gradient);
  filter: blur(18px);
  animation: band-drift var(--dur-band-core) ease-in-out infinite alternate-reverse;
}

@keyframes band-drift {
  from {
    transform: rotate(-17deg) translateY(-50%) translateX(-2.2%);
  }
  to {
    transform: rotate(-16deg) translateY(-50%) translateX(2.2%);
  }
}

/* ---------------- 层 4 · canvas 星场（§6.3.5 尺寸红线） ---------------- */

.stars {
  position: fixed;
  inset: 0;
  z-index: var(--z-canvas);
  width: 100%;
  height: 100%;
  display: block;
  pointer-events: none;
}

/* ---------------- 层 5 · 光标光晕（FR-BGD-004） ---------------- */

.cursor-glow {
  position: fixed;
  inset: 0;
  z-index: var(--z-canvas);
  pointer-events: none;
  background: var(--cursor-glow-gradient);
  opacity: 0;
  transition: opacity var(--dur-glow) ease;
}

/* ---------------- 动效降级（FR-BGD-005） ---------------- */

@media (prefers-reduced-motion: reduce) {
  .milky,
  .milky.is-core,
  .dust.d1,
  .dust.d2 {
    animation: none;
  }

  .cursor-glow {
    transition: none;
  }
}
</style>
