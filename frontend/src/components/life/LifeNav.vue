<template>
  <!--
    FR-LIFE-010：用户侧顶部导航改为复用站内 HeaderBar（深空顶栏，与 Layout 一致）。
    `.mws-console .mws-theme` 为 HeaderBar 的样式作用域；life-ui.css 将 .life-header
    覆盖为 sticky 文档流，避免继承 .mws-console 的 fixed 全屏定位。
  -->
  <div class="life-header mws-console mws-theme">
    <HeaderBar theme-toggle :theme="theme" @toggle-theme="toggleTheme" />
  </div>
</template>

<script setup>
import HeaderBar from '../console/HeaderBar.vue'
import { useLifeTheme } from '../../composables/useLifeTheme'

const { theme, toggleTheme } = useLifeTheme()
</script>
