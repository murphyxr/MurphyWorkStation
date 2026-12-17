<template>
  <!-- FR-LIFE-010：用户侧顶部导航（品牌 / 上下文 / 深浅色切换 / 头像） -->
  <header class="nav">
    <div class="nav-inner">
      <router-link class="nav-brand" to="/" aria-label="返回工作台">Murphy 工作站</router-link>
      <span class="nav-sep" aria-hidden="true"></span>
      <span class="nav-context">平行人生选择器</span>
      <div class="nav-right">
        <button
          class="icon-btn"
          type="button"
          :aria-label="theme === 'dark' ? '切换到浅色外观' : '切换到深色外观'"
          :title="theme === 'dark' ? '切换到浅色外观' : '切换到深色外观'"
          @click="toggleTheme"
        >
          <svg v-if="theme === 'dark'" width="17" height="17" viewBox="0 0 24 24" fill="none"
            stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true">
            <circle cx="12" cy="12" r="4" />
            <path
              d="M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M18.7 5.3l-1.4 1.4M6.7 17.3l-1.4 1.4" />
          </svg>
          <svg v-else width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <path d="M20.5 14.2A8.5 8.5 0 0 1 9.8 3.5 8.5 8.5 0 1 0 20.5 14.2z" />
          </svg>
        </button>
        <span class="avatar" aria-hidden="true">{{ initial }}</span>
      </div>
    </div>
  </header>
</template>

<script setup>
import { computed } from 'vue'
import { useLifeTheme } from '../../composables/useLifeTheme'
import { getUser } from '../../utils/session'

const { theme, toggleTheme } = useLifeTheme()

const initial = computed(() => {
  const user = getUser() || {}
  const name = user.nickname || user.username || 'U'
  return String(name).charAt(0).toUpperCase()
})
</script>
