<template>
  <div class="settings-shell">
    <!-- FR-NAV-002（v1.4.0）：侧栏三项菜单，无「设置」分组标题 -->
    <aside class="sidebar" aria-label="设置菜单">
      <nav class="nav" aria-label="设置导航">
        <router-link class="nav-item" :class="{ active: isUsers }" to="/settings/users">
          <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            stroke-width="1.7" aria-hidden="true">
            <circle cx="9" cy="8" r="3.2" />
            <path d="M3.5 19c0-3 2.4-4.7 5.5-4.7s5.5 1.7 5.5 4.7" />
            <path d="M16 6.2a3 3 0 0 1 0 5.6M17.5 14.6c2 .5 3.2 1.9 3.2 4.4" />
          </svg>
          <span>用户管理</span>
        </router-link>

        <router-link class="nav-item" :class="{ active: isInvites }" to="/settings/invite-codes">
          <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            stroke-width="1.7" aria-hidden="true">
            <rect x="3" y="5" width="18" height="14" rx="2" />
            <path d="M7 10h10M7 14h6" />
          </svg>
          <span>邀请码管理</span>
        </router-link>

        <router-link class="nav-item" :class="{ active: isLlm }" to="/settings/llm-api">
          <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
            stroke-width="1.7" aria-hidden="true">
            <path d="M12 3 4.5 7v5.4c0 4.3 3 7.4 7.5 8.6 4.5-1.2 7.5-4.3 7.5-8.6V7L12 3z" />
            <path d="M9 12h6M12 9v6" />
          </svg>
          <span>大模型 API</span>
        </router-link>
      </nav>

      <div class="side-foot" aria-hidden="true">MURPHY WORKSTATION<br /><span>ADMIN CONSOLE</span></div>
    </aside>

    <main class="settings-main">
      <router-view />
    </main>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const isUsers = computed(() => route.path === '/settings/users')
const isInvites = computed(() => route.path === '/settings/invite-codes')
const isLlm = computed(() => route.path === '/settings/llm-api')
</script>
