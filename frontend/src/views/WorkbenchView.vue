<template>
  <!-- FR-HOME-002：工作台欢迎页（所有已登录用户可见），欢迎语含当前用户显示名 -->
  <div class="workbench">
    <div class="workbench-wrap">
      <section class="workbench-card">
        <div class="eyebrow">WORKBENCH</div>
        <h1>欢迎回来，{{ displayName }}</h1>
        <p>
          这里是 Murphy 的个人工作站。工作台内容将在后续版本开放，当前为占位页。
        </p>
        <div class="workbench-meta">
          <span class="workbench-chip">账号 · {{ user.username || '—' }}</span>
          <span class="workbench-chip">角色 · {{ user.role || 'USER' }}</span>
          <router-link
            v-if="admin"
            class="workbench-chip workbench-link"
            to="/settings/users"
          >
            前往设置 · 用户管理 →
          </router-link>
        </div>
      </section>

      <!-- FR-LIFE-001：所有已登录用户可见的功能入口 -->
      <div class="workbench-section-label">从这里开始<span class="workbench-section-line" aria-hidden="true"></span></div>

      <router-link class="workbench-feature" to="/life" aria-label="打开平行人生选择器">
        <span class="wf-glyph" aria-hidden="true">
          <svg width="42" height="42" viewBox="0 0 48 48" fill="none" stroke="currentColor" stroke-width="1.5">
            <circle cx="18" cy="24" r="11" />
            <circle cx="30" cy="24" r="11" />
            <path d="M24 13.5v21" opacity=".55" />
            <circle cx="18" cy="24" r="2" fill="currentColor" stroke="none" />
          </svg>
        </span>
        <div class="wf-body">
          <div class="eyebrow">FEATURE 01 · PARALLEL LIFE</div>
          <h2>平行人生选择器</h2>
          <p>站在岔路口时，把几种选择交给 AI，看看每条路可能通向哪里。</p>
          <div class="wf-tags">
            <span class="wf-pill">2–4 个选项</span>
            <span class="wf-pill">AI 判断推演窗口</span>
          </div>
        </div>
        <span class="wf-arrow" aria-hidden="true">→</span>
      </router-link>

      <div class="workbench-foot">更多功能，正在路上。</div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { getUser } from '../utils/session'

const user = computed(() => getUser() || {})
const displayName = computed(() => user.value.nickname || user.value.username || '用户')
const admin = computed(() => user.value.role === 'ADMIN')
</script>

<style scoped>
.workbench-link {
  text-decoration: none;
  transition: border-color 0.25s ease, color 0.25s ease;
}

.workbench-link:hover {
  border-color: var(--cyan);
  color: var(--text);
}
</style>
