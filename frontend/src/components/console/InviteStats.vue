<template>
  <!-- FR-INV-002：统计卡 ×5（数值来自 GET /api/invite-codes/stats，前端不自行计算） -->
  <div class="stats">
    <div class="stat">
      <span class="ico" aria-hidden="true">
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="1.8"><rect x="3" y="5" width="18" height="14" rx="2" /><path d="M7 10h10M7 14h6" /></svg>
      </span>
      <div>
        <div class="label">邀请码总数</div>
        <div class="value">{{ num(stats.total) }}</div>
      </div>
    </div>

    <div class="stat">
      <span class="ico green" aria-hidden="true">
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="1.8"><path d="M20 6 9 17l-5-5" /></svg>
      </span>
      <div>
        <div class="label">当前可用</div>
        <div class="value">{{ num(stats.available) }}</div>
      </div>
    </div>

    <div class="stat">
      <span class="ico amber" aria-hidden="true">
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="1.8"><circle cx="12" cy="12" r="8.5" /><path d="M12 7.5V12l3 2" /></svg>
      </span>
      <div>
        <div class="label">已用完</div>
        <div class="value">{{ num(stats.exhausted) }}</div>
      </div>
    </div>

    <div class="stat">
      <span class="ico red" aria-hidden="true">
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="1.8"><circle cx="12" cy="12" r="8.5" /><path d="M12 7.5V12l3 2" /></svg>
      </span>
      <div>
        <div class="label">已过期</div>
        <div class="value">{{ num(stats.expired) }}</div>
      </div>
    </div>

    <div class="stat">
      <span class="ico gray" aria-hidden="true">
        <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="1.8"><circle cx="12" cy="12" r="8.5" /><path d="M6 6l12 12" /></svg>
      </span>
      <div>
        <div class="label">已禁用</div>
        <div class="value">{{ num(stats.disabled) }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  stats: {
    type: Object,
    default: () => ({ total: 0, available: 0, exhausted: 0, expired: 0, disabled: 0 })
  }
})

function num(value) {
  return value === null || value === undefined ? 0 : value
}
</script>
