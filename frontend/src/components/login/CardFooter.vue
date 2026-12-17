<template>
  <footer class="card-foot">
    <span class="secure">
      <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor"
        stroke-width="2" aria-hidden="true">
        <rect x="4" y="10" width="16" height="10" rx="2" />
        <path d="M8 10V7a4 4 0 0 1 8 0v3" />
      </svg>
      TLS 安全通道
    </span>
    <span>© 2026 Murphy Station</span>
  </footer>
</template>

<script setup>
/** 卡片页脚（§6.1 CardFooter） */
</script>

<style scoped>
.card-foot {
  margin-top: var(--sp-9);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-5);
  font-size: var(--fs-foot);
  color: var(--foot);
  letter-spacing: 0.04em;
}

.secure {
  display: inline-flex;
  align-items: center;
  gap: var(--sp-2);
}
</style>
