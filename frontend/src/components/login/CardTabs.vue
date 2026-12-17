<template>
  <!-- FR-REG-001 / NFR-A11Y-004：role=tablist + tab + aria-selected -->
  <div class="tabs" role="tablist" aria-label="登录与注册">
    <button
      v-for="item in tabs"
      :id="'tab-' + item.key"
      :key="item.key"
      type="button"
      role="tab"
      class="tab"
      :class="{ 'is-active': modelValue === item.key }"
      :aria-selected="modelValue === item.key"
      :aria-controls="'pane-' + item.key"
      :tabindex="modelValue === item.key ? 0 : -1"
      @click="select(item.key)"
      @keydown="onKeydown($event, item.key)"
    >
      {{ item.label }}
    </button>
  </div>
</template>

<script setup>
const props = defineProps({
  modelValue: { type: String, default: 'login' }
})

const emit = defineEmits(['update:modelValue'])

const tabs = [
  { key: 'login', label: '登录' },
  { key: 'register', label: '注册' }
]

function select(key) {
  if (key !== props.modelValue) emit('update:modelValue', key)
}

/** 页签键盘导航：← → Home End（roving tabindex，4.1.2 Tab 顺序从页签开始） */
function onKeydown(event, key) {
  const keys = tabs.map((item) => item.key)
  const index = keys.indexOf(key)
  let next = null
  if (event.key === 'ArrowRight') next = keys[(index + 1) % keys.length]
  else if (event.key === 'ArrowLeft') next = keys[(index - 1 + keys.length) % keys.length]
  else if (event.key === 'Home') next = keys[0]
  else if (event.key === 'End') next = keys[keys.length - 1]
  if (!next) return
  event.preventDefault()
  emit('update:modelValue', next)
  const target = document.getElementById('tab-' + next)
  if (target) target.focus()
}
</script>

<style scoped>
.tabs {
  display: flex;
  gap: var(--sp-12);
  margin-bottom: var(--sp-10);
  border-bottom: 1px solid var(--tabs-border);
}

.tab {
  position: relative;
  border: 0;
  background: transparent;
  padding: 0 0 var(--sp-5);
  font-family: inherit;
  font-size: var(--fs-tab);
  font-weight: 500;
  letter-spacing: 0.06em;
  color: var(--tab-idle);
  cursor: pointer;
  transition: color var(--dur-tab) ease;
}

.tab:hover {
  color: var(--tab-hover);
}

/* FR-LGN-001：选中态文字 var(--tab-active) + 2px 渐变下划线 */
.tab.is-active {
  color: var(--tab-active);
}

.tab.is-active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  border-radius: 2px;
  background: var(--tab-underline);
  box-shadow: 0 0 12px var(--tab-underline-glow);
}
</style>
