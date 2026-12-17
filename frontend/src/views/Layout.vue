<template>
  <el-container class="layout">
    <el-header class="header">
      <div class="left">
        <span class="logo">Murphy 工作站</span>
        <el-menu mode="horizontal" :default-active="activeMenu" :ellipsis="false" router class="menu">
          <el-menu-item index="/users">用户管理</el-menu-item>
        </el-menu>
      </div>

      <div class="right">
        <el-dropdown @command="onCommand">
          <span class="user-trigger">
            <el-avatar :size="26" class="avatar">{{ initial }}</el-avatar>
            <span class="name">{{ displayName }}</span>
            <el-icon><CaretBottom /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </el-header>

    <el-main class="main">
      <router-view />
    </el-main>
  </el-container>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { CaretBottom } from '@element-plus/icons-vue'
import { clearSession, getUser } from '../utils/session'

const route = useRoute()
const router = useRouter()

const user = ref(getUser() || {})

const activeMenu = computed(() => route.path)
const displayName = computed(() => user.value.nickname || user.value.username || '未登录')
const initial = computed(() => (displayName.value || '?').charAt(0).toUpperCase())

async function onCommand(cmd) {
  if (cmd !== 'logout') return
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch {
    return
  }
  clearSession()
  router.push('/login')
}
</script>

<style scoped>
.layout {
  height: 100%;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #ebeef5;
  padding: 0 24px;
}

.left {
  display: flex;
  align-items: center;
  gap: 24px;
}

.logo {
  font-size: 18px;
  font-weight: 700;
  color: #2f4a7d;
  letter-spacing: 1px;
}

.menu {
  border-bottom: none;
}

.right {
  display: flex;
  align-items: center;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  outline: none;
}

.avatar {
  background: #2f4a7d;
}

.name {
  font-size: 14px;
  color: #303133;
}

.main {
  padding: 20px;
}
</style>
