<template>
  <div class="login-page">
    <!-- FR-BGD-001：5 层宇宙背景 -->
    <SpaceBackground />

    <!-- HUD 角标（FR-RSP-001：≤980px 隐藏） -->
    <div class="hud" aria-hidden="true">
      <span></span><span></span><span></span><span></span>
    </div>

    <main class="shell">
      <!-- 桌面端左栏 -->
      <BrandPanel :weather="weather" :clock="clock" />

      <!-- 右栏：移动端品牌条 + 紧凑天气条 + 卡片 -->
      <section class="panel" aria-label="登录与注册">
        <div class="ring" aria-hidden="true"></div>

        <div class="mobile-brand">
          <div class="mark" aria-hidden="true">M</div>
          <div class="txt">
            <b>Murphy 工作站</b>
            <span>MURPHY WORKSTATION</span>
          </div>
        </div>

        <div class="mobile-weather">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            stroke-width="1.6" aria-hidden="true">
            <circle cx="12" cy="12" r="4.2" />
            <path
              d="M12 2.6v2.2M12 19.2v2.2M2.6 12h2.2M19.2 12h2.2M5.4 5.4l1.5 1.5M17.1 17.1l1.5 1.5M18.6 5.4l-1.5 1.5M6.9 17.1l-1.5 1.5" />
          </svg>
          <b>{{ mobileTemp }}</b>
          <span>{{ mobileCondition }}</span>
          <span aria-hidden="true">·</span>
          <span class="m-city">{{ mobileCity }}</span>
          <!-- FR-WTH-004：IP 定位失败回退默认城市时，移动端同样标注 -->
          <span v-if="isFallbackLocation" class="m-city-note">· 默认位置</span>
          <span class="m-time">{{ clock.time }}</span>
        </div>

        <AuthCard v-model="activeTab" />
      </section>
    </main>
  </div>
</template>

<script setup>
/**
 * 登录页（MWS-SPEC-001 §6.1 LoginView）
 * 页面级状态：activeTab / weather / clock（§6.2.1）。
 */
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import SpaceBackground from '../components/login/SpaceBackground.vue'
import BrandPanel from '../components/login/BrandPanel.vue'
import AuthCard from '../components/login/AuthCard.vue'
import { fetchWeather } from '../api/auth'
import { useClock } from '../composables/useClock'

/** FR-WTH-001：天气每 10 分钟刷新 */
const WEATHER_REFRESH_INTERVAL = 10 * 60 * 1000

const activeTab = ref('login')
const weather = ref(null)
const { time, date } = useClock()
const clock = computed(() => ({ time: time.value, date: date.value }))

const mobileTemp = computed(() => {
  const temp = weather.value && weather.value.temp
  return temp === null || temp === undefined ? '--' : temp + '°'
})
const mobileCondition = computed(() => (weather.value && weather.value.condition) || '--')
const mobileCity = computed(() => (weather.value && weather.value.city) || '--')

// FR-WTH-004：locationSource === 'default' 表示 IP 定位失败、回退到服务端默认城市
const isFallbackLocation = computed(() => {
  const source = weather.value && weather.value.locationSource
  return typeof source === 'string' && source.toLowerCase() === 'default'
})

let weatherTimer = 0

/** FR-WTH-003：失败静默降级为 --，不弹窗、不隐藏面板 */
async function loadWeather() {
  try {
    const body = await fetchWeather()
    weather.value = body && body.code === 0 && body.data ? body.data : null
  } catch (error) {
    weather.value = null
  }
}

onMounted(() => {
  // 整页深色底只作用于登录页，离开时移除，避免影响后台页面（styles.css 的浅色主题）
  document.body.classList.add('mws-login-active')
  loadWeather()
  weatherTimer = window.setInterval(loadWeather, WEATHER_REFRESH_INTERVAL)
})

onBeforeUnmount(() => {
  document.body.classList.remove('mws-login-active')
  window.clearInterval(weatherTimer)
  weatherTimer = 0
})
</script>

<style>
/* 登录页独占整屏，需覆盖 styles.css 中后台页面使用的浅色 body 背景。
   用 body 类名而非直接覆盖 body，保证生产构建（CSS 静态合并）时
   离开登录页后不会污染 /users 等后台页面。 */
body.mws-login-active { background: var(--void); overflow: hidden; }
</style>

<style scoped>
.login-page {
  position: fixed;
  inset: 0;
  overflow-x: hidden;
  overflow-y: auto;
  background: var(--void);
  color: var(--text);
  -webkit-font-smoothing: antialiased;
}

/* ---------------- HUD 角标 ---------------- */
.hud { position: fixed; inset: var(--sp-7); z-index: var(--z-hud); pointer-events: none; }
.hud span {
  position: absolute;
  width: var(--sp-10);
  height: var(--sp-10);
  border: 1px solid var(--hud-border);
}
.hud span:nth-child(1) { top: 0; left: 0; border-width: 1px 0 0 1px; }
.hud span:nth-child(2) { top: 0; right: 0; border-width: 1px 1px 0 0; }
.hud span:nth-child(3) { bottom: 0; left: 0; border-width: 0 0 1px 1px; }
.hud span:nth-child(4) { bottom: 0; right: 0; border-width: 0 1px 1px 0; }

/* ---------------- §6.3.1 主容器 ---------------- */
.shell {
  position: relative;
  z-index: var(--z-shell);
  min-height: 100%;
  display: grid;
  grid-template-columns: 1.12fr 1fr;
  align-items: center;
  gap: 4vw;
  padding: 0 clamp(24px, 6vw, 110px);
  max-width: 1560px;
  margin: 0 auto;
}

.panel {
  position: relative;
  justify-self: end;
  width: var(--card-width);
  animation: rise var(--dur-rise) var(--ease-out) var(--delay-rise-right) both;
}

/* 卡片外环：90s 旋转（FR-RSP-001：≤980px 隐藏） */
.ring {
  position: absolute;
  width: var(--ring-size);
  height: var(--ring-size);
  left: 50%;
  top: 50%;
  margin: var(--ring-offset) 0 0 var(--ring-offset);
  border-radius: 50%;
  border: 1px dashed var(--ring-outer);
  animation: spin var(--dur-spin) linear infinite;
  pointer-events: none;
}
.ring::before,
.ring::after { content: ''; position: absolute; border-radius: 50%; }
.ring::before { inset: var(--ring-inset-1); border: 1px solid var(--ring-middle); }
.ring::after { inset: var(--ring-inset-2); border: 1px dashed var(--ring-inner); }

@keyframes spin { to { transform: rotate(360deg); } }
@keyframes rise {
  from { opacity: 0; transform: translateY(18px); }
  to { opacity: 1; transform: translateY(0); }
}

/* 移动端专属元素，桌面端隐藏 */
.mobile-brand,
.mobile-weather { display: none; }

/* ---------------- FR-RSP-001：≤980px 单栏 ---------------- */
@media (max-width: 980px) {
  .hud,
  .ring { display: none; }

  .shell {
    grid-template-columns: 1fr;
    justify-items: center;
    gap: 0;
    padding: var(--sp-11) var(--sp-9);
    max-width: 520px;
  }

  .panel { justify-self: center; width: 100%; }

  .mobile-brand {
    display: flex;
    align-items: center;
    gap: var(--sp-5);
    margin-bottom: var(--sp-8);
  }
  .mobile-brand .mark {
    width: var(--size-mark-mobile);
    height: var(--size-mark-mobile);
    flex: 0 0 auto;
    border-radius: var(--radius-mark-mobile);
    display: grid;
    place-items: center;
    font-size: var(--fs-mark-mobile);
    font-weight: 700;
    letter-spacing: 0.5px;
    color: var(--mark-text);
    background: var(--mark-gradient);
    box-shadow: var(--mark-shadow);
  }
  .mobile-brand .txt { line-height: 1.35; }
  .mobile-brand .txt b {
    display: block;
    font-size: var(--fs-mobile-brand);
    letter-spacing: 0.08em;
    color: var(--m-brand-text);
  }
  .mobile-brand .txt span {
    font-size: var(--fs-mobile-brand-sub);
    letter-spacing: 0.26em;
    color: var(--muted);
  }

  .mobile-weather {
    display: flex;
    align-items: center;
    gap: 9px;
    margin-bottom: var(--sp-6);
    padding: var(--sp-4) var(--sp-6);
    border-radius: var(--radius-strip);
    background: var(--m-weather-bg);
    border: 1px solid var(--m-weather-border);
    backdrop-filter: blur(10px);
    -webkit-backdrop-filter: blur(10px);
    font-size: var(--fs-mobile-weather);
    color: var(--m-weather-text);
  }
  .mobile-weather svg { flex: 0 0 auto; color: var(--w-icon-text); }
  .mobile-weather b {
    font-size: var(--fs-mobile-temp);
    font-weight: 600;
    color: var(--w-condition);
  }
  .mobile-weather .m-city {
    min-width: 0;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }
  /* FR-WTH-004：默认位置标记，12.5px / --m-weather-text，与桌面端同样的克制写法 */
  .mobile-weather .m-city-note {
    flex: 0 0 auto;
    margin-left: var(--sp-1);
    font-size: var(--fs-mobile-weather);
    letter-spacing: 0.02em;
    color: var(--m-weather-text);
    white-space: nowrap;
  }
  .mobile-weather .m-time {
    flex: 0 0 auto;
    margin-left: auto;
    font-family: var(--font-mono);
    font-size: var(--fs-mobile-time);
    letter-spacing: 0.04em;
    color: var(--m-weather-time);
  }
}

/* FR-RSP-001 / FR-RSP-004：矮屏由页面整体滚动承接，卡片保持完整 */
@media (max-height: 780px) and (min-width: 981px) {
  .shell { padding-top: 28px; padding-bottom: 28px; }
}

/* FR-BGD-005：关闭入场动画与旋转环 */
@media (prefers-reduced-motion: reduce) {
  .panel { animation: none; }
  .ring { animation: none; }
}
</style>
