<template>
  <div class="card">
    <!-- FR-BGD-005：扫描线（reduced-motion 下关闭） -->
    <div class="scan" aria-hidden="true"></div>

    <CardTabs v-model="tab" />

    <!-- FR-RSP-002 / FR-RSP-003：两个面板绝对定位叠放，容器高度由脚本驱动 -->
    <div ref="panesRef" class="panes" :style="panesStyle">
      <div
        id="pane-login"
        class="pane"
        :class="{ 'is-active': tab === 'login' }"
        role="tabpanel"
        aria-labelledby="tab-login"
        :aria-hidden="tab !== 'login'"
      >
        <LoginPane :prefill-username="prefillUsername" />
      </div>

      <div
        id="pane-register"
        class="pane"
        :class="{ 'is-active': tab === 'register' }"
        role="tabpanel"
        aria-labelledby="tab-register"
        :aria-hidden="tab !== 'register'"
      >
        <RegisterPane @registered="onRegistered" @switch-login="selectTab('login')" />
      </div>
    </div>

    <CardFooter />
  </div>
</template>

<script setup>
/**
 * 登录卡片（§6.1 AuthCard）
 * 卡片外观自绘（CON-01）；页签切换由 usePaneHeight 驱动高度过渡。
 */
import { computed, ref } from 'vue'
import CardTabs from './CardTabs.vue'
import LoginPane from './LoginPane.vue'
import RegisterPane from './RegisterPane.vue'
import CardFooter from './CardFooter.vue'
import { usePaneHeight } from '../../composables/usePaneHeight'

const props = defineProps({
  modelValue: { type: String, default: 'login' }
})

const emit = defineEmits(['update:modelValue', 'registered'])

const tab = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const panesRef = ref(null)
const { height } = usePaneHeight(panesRef, tab)

const panesStyle = computed(() =>
  height.value === null ? undefined : { height: height.value + 'px' }
)

// FR-REG-006：注册成功后切回登录页签并回填用户名
const prefillUsername = ref('')

function onRegistered(username) {
  prefillUsername.value = username || ''
  tab.value = 'login'
  emit('registered', username)
}

function selectTab(key) {
  tab.value = key
}
</script>

<style scoped>
.card {
  position: relative;
  padding: var(--card-padding);
  border-radius: var(--radius);
  background: var(--card);
  border: 1px solid var(--card-border);
  backdrop-filter: blur(20px) saturate(130%);
  -webkit-backdrop-filter: blur(20px) saturate(130%);
  box-shadow: var(--card-shadow);
  overflow: hidden;
}

/* 卡片四角 HUD 装饰 */
.card::before,
.card::after {
  content: '';
  position: absolute;
  width: var(--sp-12);
  height: var(--sp-12);
  border-color: var(--cyan);
  border-style: solid;
  opacity: 0.6;
}

.card::before {
  top: var(--sp-4);
  left: var(--sp-4);
  border-width: 1px 0 0 1px;
  border-top-left-radius: var(--radius-corner);
}

.card::after {
  bottom: var(--sp-4);
  right: var(--sp-4);
  border-width: 0 1px 1px 0;
  border-bottom-right-radius: var(--radius-corner);
}

.scan {
  position: absolute;
  left: 0;
  right: 0;
  height: 1px;
  background: var(--scan-line);
  animation: scan var(--dur-scan) linear infinite;
  opacity: 0.6;
}

@keyframes scan {
  0% {
    top: 0;
    opacity: 0;
  }
  12% {
    opacity: 0.7;
  }
  88% {
    opacity: 0.7;
  }
 100% {
    /* -1px：让扫描线始终留在 padding box 内，避免给卡片贡献 1px 溢出
       （FR-RSP-003 要求 card.scrollHeight === card.clientHeight） */
    top: calc(100% - 1px);
    opacity: 0;
  }
}

/* ---------------- §6.3.4 面板容器（实现红线） ---------------- */

.panes {
  position: relative;
  overflow: hidden; /* 必须：防止隐藏面板撑出溢出 */
  transition: height var(--dur-pane) var(--ease-out);
  will-change: height;
}

.pane {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 0; /* 必须：非活动面板不得贡献高度，否则卡片出现滚动条 */
  overflow: hidden;
  opacity: 0;
  visibility: hidden;
  pointer-events: none;
  transition: opacity var(--dur-fade) ease;
}

.pane.is-active {
  height: auto;
  opacity: 1;
  visibility: visible;
  pointer-events: auto;
}

/* ---------------- FR-RSP-001 断点 ---------------- */

@media (max-width: 980px) {
  .card {
    padding: var(--card-padding-md);
    border-radius: var(--radius-card-md);
  }

  .card :deep(.card-head h2) {
    font-size: var(--fs-title-md);
  }
}

@media (max-width: 380px) {
  .card {
    padding: var(--card-padding-sm);
  }

  .card :deep(.card-head h2) {
    font-size: var(--fs-title-sm);
  }

  .card :deep(.row-between) {
    font-size: var(--fs-foot);
  }
}

/* ---------------- FR-BGD-005 动效降级 ---------------- */

@media (prefers-reduced-motion: reduce) {
  .scan {
    display: none;
    animation: none;
  }
}
</style>
