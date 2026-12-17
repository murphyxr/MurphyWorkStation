<template>
  <div class="page-head">
    <div>
      <div class="eyebrow">{{ eyebrow }}</div>
      <h1>{{ title }}</h1>
      <p>{{ subtitle }}</p>
    </div>
    <span class="session"><i aria-hidden="true"></i>管理员会话</span>
  </div>
</template>

<script setup>
/** 设置页页头（§6.3 PageHead）：英文 eyebrow + 中文标题 + 副标题 + 管理员会话状态 */
defineProps({
  eyebrow: { type: String, required: true },
  title: { type: String, required: true },
  subtitle: { type: String, default: '' }
})
</script>
