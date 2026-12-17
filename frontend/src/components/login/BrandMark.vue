<template>
  <div class="brand-mark">
    <div class="mark" aria-hidden="true">M</div>
    <div class="mark-sub">Murphy Workstation</div>
  </div>
</template>

<script setup>
/** 品牌徽标 + 英文名（§6.1 BrandMark） */
</script>

<style scoped>
.brand-mark {
  display: flex;
  align-items: center;
  gap: var(--sp-6);
}

.mark {
  width: var(--size-mark);
  height: var(--size-mark);
  flex: 0 0 auto;
  border-radius: var(--radius-mark);
  display: grid;
  place-items: center;
  font-weight: 700;
  font-size: var(--fs-mark);
  letter-spacing: 0.5px;
  color: var(--mark-text);
  background: var(--mark-gradient);
  box-shadow: var(--mark-shadow);
}

.mark-sub {
  font-size: var(--fs-brand-en);
  letter-spacing: 0.32em;
  color: var(--brand-sub);
  text-transform: uppercase;
}
</style>
