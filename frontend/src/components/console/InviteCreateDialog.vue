<template>
  <!-- FR-INV-005：新建邀请码弹窗（深空玻璃，eyebrow NEW INVITATION） -->
  <el-dialog
    v-model="visible"
    align-center
    append-to-body
    :show-close="false"
    :close-on-click-modal="false"
    width="500px"
    class="mws-dialog mws-theme"
    modal-class="mws-modal"
    @closed="resetForm"
  >
    <template #header>
      <div class="dialog-head">
        <div>
          <div class="eyebrow">NEW INVITATION</div>
          <h2>新建邀请码</h2>
        </div>
        <button class="dialog-close" type="button" aria-label="关闭" @click="close">×</button>
      </div>
    </template>

    <el-form ref="formRef" :model="form" :rules="rules" label-width="82px" label-position="right">
      <el-form-item label="邀请码" prop="code">
        <el-input v-model="form.code" placeholder="留空自动生成，如 MWS-XXXXXXXX" maxlength="64" />
        <div class="form-hint">留空由服务端自动生成；可自定义，仅支持字母、数字、- 和 _，最长 64 位</div>
      </el-form-item>

      <el-form-item label="可用次数" prop="maxUses">
        <el-input v-model="form.maxUses" type="number" min="1" max="1000" placeholder="1"
          class="uses-input" />
        <div class="form-hint">1 – 1000 次</div>
      </el-form-item>

      <el-form-item label="过期时间" prop="expireAt">
        <el-input v-model="form.expireAt" placeholder="留空为长期有效" />
        <div class="form-hint">格式 2026-12-31 23:59:59，需晚于当前时间；留空表示长期有效</div>
      </el-form-item>

      <el-form-item label="备注" prop="remark">
        <el-input v-model="form.remark" placeholder="如：给张三注册用" maxlength="255" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button class="btn-primary" :loading="saving" @click="onSubmit">创建</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 新建邀请码（FR-INV-005）
 * 提交 POST /api/invite-codes；成功后 emit('created', 创建结果)，失败时保持弹窗
 * （错误 message 由 http.js 拦截器统一提示）。
 */
import { computed, reactive, ref } from 'vue'
import { createInviteCode } from '../../api'

const props = defineProps({
  modelValue: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'created'])

const CODE_RE = /^[A-Za-z0-9_-]+$/
const EXPIRE_RE = /^(\d{4})-(\d{2})-(\d{2})[ T](\d{2}):(\d{2})(?::(\d{2}))?$/

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const formRef = ref()
const saving = ref(false)
const form = reactive({ code: '', maxUses: '1', expireAt: '', remark: '' })

function validateCode(rule, value, callback) {
  const code = (value || '').trim()
  if (!code) return callback()
  if (code.length > 64) return callback(new Error('邀请码长度不能超过 64 位'))
  if (!CODE_RE.test(code)) return callback(new Error('仅支持字母、数字、- 和 _'))
  return callback()
}

function validateMaxUses(rule, value, callback) {
  const count = Number(value)
  if (!Number.isInteger(count) || count < 1 || count > 1000) {
    return callback(new Error('可用次数需在 1-1000 之间'))
  }
  return callback()
}

function parseExpire(text) {
  const match = EXPIRE_RE.exec(text)
  if (!match) return null
  const iso = match[1] + '-' + match[2] + '-' + match[3] + 'T' + match[4] + ':' + match[5] + ':' + (match[6] || '00')
  return { iso, time: new Date(iso).getTime() }
}

function validateExpireAt(rule, value, callback) {
  const text = (value || '').trim()
  if (!text) return callback()
  const parsed = parseExpire(text)
  if (!parsed) return callback(new Error('格式应为 2026-12-31 23:59:59'))
  if (Number.isNaN(parsed.time)) return callback(new Error('过期时间格式不正确'))
  if (parsed.time <= Date.now()) return callback(new Error('过期时间需晚于当前时间'))
  return callback()
}

const rules = {
  code: [{ validator: validateCode, trigger: 'blur' }],
  maxUses: [{ validator: validateMaxUses, trigger: 'blur' }],
  expireAt: [{ validator: validateExpireAt, trigger: 'blur' }],
  remark: [{ max: 255, message: '备注不能超过 255 个字符', trigger: 'blur' }]
}

function close() {
  visible.value = false
}

function resetForm() {
  form.code = ''
  form.maxUses = '1'
  form.expireAt = ''
  form.remark = ''
  if (formRef.value) formRef.value.clearValidate()
}

async function onSubmit() {
  if (saving.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    const raw = (form.expireAt || '').trim()
    const expireAt = raw ? parseExpire(raw).iso : null
    const created = await createInviteCode({
      code: (form.code || '').trim(),
      maxUses: Number(form.maxUses),
      expireAt,
      remark: (form.remark || '').trim()
    })
    emit('created', created || { code: (form.code || '').trim() })
    close()
  } catch (error) {
    /* http.js 拦截器已提示后端 message（如「邀请码已存在」） */
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.uses-input {
  width: 120px;
}
</style>
