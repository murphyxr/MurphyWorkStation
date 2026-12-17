<template>
  <!-- 管理端外壳：深空背景 + 顶栏 + 内容区（FR-NAV-001 / FR-NAV-004） -->
  <div class="mws-console mws-theme">
    <SpaceBackground />
    <div class="console-shell">
      <HeaderBar />
      <div class="console-body">
        <router-view />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted } from 'vue'
import SpaceBackground from '../components/login/SpaceBackground.vue'
import HeaderBar from '../components/console/HeaderBar.vue'

onMounted(() => {
  // 深色底只作用于管理端；与登录页的 body.mws-login-active 互斥，离开时移除
  document.body.classList.add('mws-console-active')
})

onBeforeUnmount(() => {
  document.body.classList.remove('mws-console-active')
})
</script>
