<template>
  <!-- FR-WTH-001：天气信息展示；FR-WTH-003：失败时数值位显示 --；FR-WTH-004：地点由 IP 定位 -->
  <section class="weather" aria-label="天气信息">
    <div class="w-main">
      <div class="w-icon" aria-hidden="true">
        <svg v-if="icon === 'snow'" width="26" height="26" viewBox="0 0 24 24" fill="none"
          stroke="currentColor" stroke-width="1.6">
          <path d="M12 3v18M4.2 7.5l15.6 9M19.8 7.5l-15.6 9" />
          <path d="M9.6 4.4 12 6.8l2.4-2.4M9.6 19.6 12 17.2l2.4 2.4" />
        </svg>
        <svg v-else-if="icon === 'rain'" width="26" height="26" viewBox="0 0 24 24" fill="none"
          stroke="currentColor" stroke-width="1.6">
          <path d="M7 14.5a4 4 0 0 1 .6-7.9A5 5 0 0 1 17.4 8a3.5 3.5 0 0 1 .6 6.5" />
          <path d="M8 17.5l-1 2.8M12 17.5l-1 2.8M16 17.5l-1 2.8" />
        </svg>
        <svg v-else-if="icon === 'cloud'" width="26" height="26" viewBox="0 0 24 24" fill="none"
          stroke="currentColor" stroke-width="1.6">
          <path d="M6.8 18a4.3 4.3 0 0 1 .5-8.6 5.2 5.2 0 0 1 9.9 1.5A3.7 3.7 0 0 1 17 18H6.8Z" />
        </svg>
        <svg v-else width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="1.6">
          <circle cx="12" cy="12" r="4.2" />
          <path
            d="M12 2.6v2.2M12 19.2v2.2M2.6 12h2.2M19.2 12h2.2M5.4 5.4l1.5 1.5M17.1 17.1l1.5 1.5M18.6 5.4l-1.5 1.5M6.9 17.1l-1.5 1.5" />
        </svg>
      </div>

      <div class="w-temp">
        <span class="w-temp-value">{{ tempText }}</span>
        <small>°C</small>
      </div>

      <div class="w-sep" aria-hidden="true"></div>

      <div class="w-desc">
        <strong>{{ conditionText }}</strong>
        <span class="w-city">{{ cityText }}</span>
        <!-- FR-WTH-004：locationSource === 'default' 时地点为服务端默认城市，低调标注以免误导 -->
        <span v-if="isFallbackLocation" class="w-city-note">· 默认位置</span>
      </div>

      <div class="w-clock">
        <b>{{ clock.time }}</b>
        <span>{{ clock.date }}</span>
      </div>
    </div>

    <div class="w-meta">
      <span><i>最高</i>{{ degreeText(weather && weather.high) }}</span>
      <span><i>最低</i>{{ degreeText(weather && weather.low) }}</span>
      <span><i>体感</i>{{ degreeText(weather && weather.feelsLike) }}</span>
      <span><i>湿度</i>{{ percentText(weather && weather.humidity) }}</span>
      <span><i>空气</i>{{ textOf(weather && weather.aqi) }}</span>
    </div>

    <div class="w-tip">
      <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor"
        stroke-width="1.7" aria-hidden="true">
        <path
          d="M12 3.5a4 4 0 0 1 4 4v6.2l1.6 2.6a1 1 0 0 1-.9 1.5H7.3a1 1 0 0 1-.9-1.5L8 13.7V7.5a4 4 0 0 1 4-4Z" />
        <path d="M10 21h4" />
      </svg>
      <span><b>穿衣建议</b>　{{ tipText }}</span>
    </div>

  </section>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  weather: { type: Object, default: null },
  clock: { type: Object, default: () => ({ time: '--:--', date: '--' }) }
})

const PLACEHOLDER = '--'

function textOf(value) {
  if (value === null || value === undefined || value === '') return PLACEHOLDER
  return String(value)
}

function degreeText(value) {
  const text = textOf(value)
  return text === PLACEHOLDER ? text : text + '°'
}

function percentText(value) {
  const text = textOf(value)
  return text === PLACEHOLDER ? text : text + '%'
}

const tempText = computed(() => textOf(props.weather && props.weather.temp))
const conditionText = computed(() => textOf(props.weather && props.weather.condition))
const cityText = computed(() => textOf(props.weather && props.weather.city))
const tipText = computed(() => textOf(props.weather && props.weather.clothingTip))

// FR-WTH-004：locationSource === 'default' 表示 IP 定位失败、回退到服务端默认城市
const isFallbackLocation = computed(() => {
  const source = props.weather && props.weather.locationSource
  return typeof source === 'string' && source.toLowerCase() === 'default'
})

// 依据天气状况选图标，不引入图标库（CON-03）
const icon = computed(() => {
  const condition = (props.weather && props.weather.condition) || ''
  if (/雪/.test(condition)) return 'snow'
  if (/雨|雷|阵雨/.test(condition)) return 'rain'
  if (/云|阴|雾|霾/.test(condition)) return 'cloud'
  return 'sun'
})
</script>

<style scoped>
.weather {
  position: relative;
  width: var(--weather-width);
  margin-top: var(--sp-3);
  padding: var(--weather-padding);
  border-radius: var(--radius-weather);
  background: var(--weather-bg);
  border: 1px solid var(--weather-border);
  backdrop-filter: blur(16px) saturate(120%);
  -webkit-backdrop-filter: blur(16px) saturate(120%);
  box-shadow: var(--weather-shadow);
  overflow: hidden;
}

.weather::before {
  content: '';
  position: absolute;
  left: 0;
  top: 18%;
  bottom: 18%;
  width: 2px;
  border-radius: 2px;
  background: var(--weather-glow-bar);
}

.w-main {
  display: flex;
  align-items: center;
  gap: var(--sp-7);
}

.w-icon {
  width: 54px;
  height: 54px;
  flex: 0 0 54px;
  display: grid;
  place-items: center;
  border-radius: var(--radius-icon);
  color: var(--w-icon-text);
  background: var(--w-icon-bg);
  border: 1px solid var(--w-icon-border);
  box-shadow: var(--w-icon-shadow);
}

.w-temp {
  display: flex;
  align-items: flex-start;
  font-size: var(--fs-temp);
  font-weight: 600;
  line-height: 1;
  letter-spacing: -1.5px;
  background: var(--w-temp-gradient);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.w-temp small {
  font-size: var(--fs-temp-unit);
  font-weight: 500;
  letter-spacing: 0;
  margin: 4px 0 0 3px;
  -webkit-text-fill-color: var(--w-temp-unit);
  color: var(--w-temp-unit);
}

.w-sep {
  width: 1px;
  height: 34px;
  flex: 0 0 auto;
  background: var(--w-separator);
}

.w-desc strong {
  display: block;
  font-size: var(--fs-condition);
  font-weight: 500;
  color: var(--w-condition);
  letter-spacing: 0.02em;
}

.w-desc span {
  font-size: var(--fs-city);
  color: var(--w-city);
  letter-spacing: 0.04em;
}

/* FR-WTH-004：回退默认城市时的低调提示（12px / --muted，不做成警告条） */
.w-desc .w-city-note {
  font-size: var(--fs-city);
  color: var(--muted);
  letter-spacing: 0.02em;
  margin-left: var(--sp-1);
  white-space: nowrap;
}

.w-clock {
  margin-left: auto;
  text-align: right;
  line-height: 1.4;
}

.w-clock b {
  display: block;
  font-family: var(--font-mono);
  font-size: var(--fs-clock);
  font-weight: 500;
  color: var(--w-clock);
  letter-spacing: 0.04em;
}

.w-clock span {
  font-size: var(--fs-date);
  color: var(--w-date);
  letter-spacing: 0.06em;
}

.w-meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-2) var(--sp-8);
  margin-top: var(--sp-6);
  font-size: var(--fs-metric);
  color: var(--w-meta);
}

.w-meta i {
  font-style: normal;
  color: var(--w-meta-key);
  margin-right: 5px;
}

.w-tip {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  margin-top: var(--sp-6);
  padding-top: var(--sp-6);
  border-top: 1px dashed var(--w-tip-border);
  font-size: var(--fs-tip);
  line-height: 1.65;
  color: var(--w-tip);
}

.w-tip svg {
  flex: 0 0 auto;
  margin-top: 2px;
  color: var(--cyan);
  opacity: 0.8;
}

.w-tip b {
  color: var(--w-tip-strong);
  font-weight: 500;
}

</style>
