<template>
  <header class="topbar">
    <!-- FR-NAV-004：点击 Logo 返回工作台 / -->
    <router-link class="brand" to="/" aria-label="返回工作台" title="返回工作台">
      <span class="mark" aria-hidden="true">M</span>
      <span class="brand-text">
        <span class="brand-name">Murphy 工作站</span>
        <span class="brand-sub">MURPHY WORKSTATION</span>
      </span>
    </router-link>

    <div class="top-right">
      <!-- 可选：用户侧页面（/life*）的主题切换；仅当传入 theme-toggle 时渲染，其它页面不受影响 -->
      <button
        v-if="themeToggle"
        class="gear-btn theme-btn"
        type="button"
        :aria-label="themeToggleLabel"
        :title="themeToggleLabel"
        @click="emit('toggle-theme')"
      >
        <svg v-if="theme === 'dark'" width="19" height="19" viewBox="0 0 24 24" fill="none"
          stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true">
          <circle cx="12" cy="12" r="4" />
          <path
            d="M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M18.7 5.3l-1.4 1.4M6.7 17.3l-1.4 1.4" />
        </svg>
        <svg v-else width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <path d="M20.5 14.2A8.5 8.5 0 0 1 9.8 3.5 8.5 8.5 0 1 0 20.5 14.2z" />
        </svg>
      </button>

      <!-- FR-NAV-001 / FR-AUTH-001：设置图标仅 ADMIN 渲染；在设置页有青色激活态 -->
      <router-link
        v-if="admin"
        class="gear-btn"
        :class="{ active: inSettings }"
        to="/settings/users"
        aria-label="设置"
        title="设置"
      >
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="1.7" aria-hidden="true">
          <circle cx="12" cy="12" r="3.1" />
          <path
            d="M19.4 15a1.7 1.7 0 0 0 .34 1.87l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.7 1.7 0 0 0-1.87-.34 1.7 1.7 0 0 0-1.03 1.56V21a2 2 0 1 1-4 0v-.09A1.7 1.7 0 0 0 8.9 19.3a1.7 1.7 0 0 0-1.87.34l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.7 1.7 0 0 0 4.5 15a1.7 1.7 0 0 0-1.56-1.03H2.9a2 2 0 1 1 0-4h.09A1.7 1.7 0 0 0 4.5 8.9a1.7 1.7 0 0 0-.34-1.87l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.7 1.7 0 0 0 8.9 4.5a1.7 1.7 0 0 0 1.03-1.56V2.9a2 2 0 1 1 4 0v.09a1.7 1.7 0 0 0 1.03 1.56 1.7 1.7 0 0 0 1.87-.34l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06A1.7 1.7 0 0 0 19.5 8.9a1.7 1.7 0 0 0 1.56 1.03h.09a2 2 0 1 0 0 4h-.09A1.7 1.7 0 0 0 19.4 15z" />
        </svg>
      </router-link>

      <!-- FR-NAV-006：头像 + 显示名下拉，退出登录 -->
      <el-dropdown trigger="click" popper-class="mws-popper mws-theme" @command="onCommand">
        <button class="user-chip" type="button" aria-label="用户菜单">
          <span class="avatar" aria-hidden="true">{{ initial }}</span>
          <span class="user-name">{{ displayName }}</span>
          <span class="role-tag" :class="{ 'is-user': !admin }">{{ roleLabel }}</span>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="logout">退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </header>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { clearSession, getUser } from '../../utils/session'
import { confirmAction } from '../../utils/console'

const props = defineProps({
  /** 是否显示主题切换按钮（仅 /life* 用户侧页面传入） */
  themeToggle: { type: Boolean, default: false },
  /** 当前主题：light / dark（仅用于切换按钮的图标与无障碍文案） */
  theme: { type: String, default: 'light' }
})

const emit = defineEmits(['toggle-theme'])

const route = useRoute()
const router = useRouter()

const user = computed(() => getUser() || {})
const admin = computed(() => user.value.role === 'ADMIN')
const displayName = computed(() => user.value.nickname || user.value.username || '未登录')
const initial = computed(() => (displayName.value || '?').charAt(0).toUpperCase())
const roleLabel = computed(() => user.value.role || 'USER')
const inSettings = computed(() => route.path.startsWith('/settings'))
const themeToggleLabel = computed(() => (props.theme === 'dark' ? '切换到浅色外观' : '切换到深色外观'))

async function onCommand(command) {
  if (command !== 'logout') return
  try {
    await confirmAction('确定要退出登录吗？', {
      title: '退出登录',
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (error) {
    return
  }
  clearSession()
  router.push('/login')
}
</script>
