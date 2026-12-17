<template>
  <!-- FR-INV-005：创建结果展示邀请码 + 一键复制 -->
  <el-dialog
    v-model="visible"
    align-center
    append-to-body
    :show-close="false"
    :close-on-click-modal="false"
    width="500px"
    class="mws-dialog mws-theme"
    modal-class="mws-modal"
  >
    <template #header>
      <div class="dialog-head">
        <div>
          <div class="eyebrow">INVITATION CREATED</div>
          <h2>邀请码已创建</h2>
        </div>
        <button class="dialog-close" type="button" aria-label="关闭" @click="visible = false">×</button>
      </div>
    </template>

    <div class="result-code">
      <strong>{{ code || '—' }}</strong>
      <el-button class="btn-primary" :disabled="!code" @click="emit('copy', code)">复制邀请码</el-button>
    </div>
    <p class="result-hint">
      请把邀请码发送给受邀成员；邀请码状态（可用 / 已用完 / 已过期 / 已禁用）以列表为准。
    </p>

    <template #footer>
      <el-button @click="visible = false">完成</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  code: { type: String, default: '' }
})

const emit = defineEmits(['update:modelValue', 'copy'])

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})
</script>
