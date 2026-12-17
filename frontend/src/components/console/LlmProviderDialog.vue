<template>
  <!-- FR-LLM-003 / FR-LLM-004：新增 / 编辑 provider + 测试连接 -->
  <el-dialog
    v-model="visible"
    align-center
    append-to-body
    :show-close="false"
    :close-on-click-modal="false"
    width="560px"
    class="mws-dialog llm-dialog mws-theme"
    modal-class="mws-modal"
  >
    <template #header>
      <div class="dialog-head">
        <div>
          <div class="eyebrow">{{ isEdit ? 'EDIT LLM PROVIDER' : 'NEW LLM PROVIDER' }}</div>
          <h2>{{ isEdit ? '编辑模型配置' : '新增模型配置' }}</h2>
        </div>
        <button class="dialog-close" type="button" aria-label="关闭" @click="visible = false">×</button>
      </div>
    </template>

    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="llm-form">
      <div class="llm-row llm-two">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" maxlength="50" placeholder="如：DeepSeek 主力" />
        </el-form-item>
        <el-form-item label="接口类型">
          <el-input model-value="OpenAI 兼容" disabled aria-label="接口类型" />
        </el-form-item>
      </div>

      <el-form-item label="Base URL" prop="baseUrl">
        <el-input v-model="form.baseUrl" maxlength="255" placeholder="https://api.deepseek.com" />
      </el-form-item>

      <el-form-item label="API Key" prop="apiKey">
        <el-input
          v-model="form.apiKey"
          type="password"
          show-password
          autocomplete="new-password"
          maxlength="512"
          :placeholder="apiKeyPlaceholder"
        />
        <div class="form-hint">{{ apiKeyHint }}</div>
      </el-form-item>

      <el-form-item label="模型名" prop="model">
        <el-input v-model="form.model" maxlength="100" placeholder="deepseek-chat" />
      </el-form-item>

      <div class="llm-row llm-three">
        <el-form-item label="温度" prop="temperature">
          <el-input v-model="form.temperature" type="number" placeholder="0.8" />
        </el-form-item>
        <el-form-item label="最大输出 tokens" prop="maxTokens">
          <el-input v-model="form.maxTokens" type="number" placeholder="3000" />
        </el-form-item>
        <el-form-item label="超时（秒）" prop="timeoutSeconds">
          <el-input v-model="form.timeoutSeconds" type="number" placeholder="90" />
        </el-form-item>
      </div>

      <div class="llm-switches">
        <div class="llm-switch-row">
          <button
            class="llm-switch"
            :class="{ on: form.enabled }"
            type="button"
            role="switch"
            :aria-checked="form.enabled ? 'true' : 'false'"
            aria-label="启用"
            @click="form.enabled = !form.enabled"
          >
            <span class="llm-switch-knob" aria-hidden="true"></span>
          </button>
          <span>启用</span>
        </div>
        <div class="llm-switch-row">
          <button
            class="llm-switch"
            :class="{ on: form.isDefault }"
            type="button"
            role="switch"
            :aria-checked="form.isDefault ? 'true' : 'false'"
            aria-label="设为默认"
            @click="form.isDefault = !form.isDefault"
          >
            <span class="llm-switch-knob" aria-hidden="true"></span>
          </button>
          <span>设为默认</span>
        </div>
      </div>

      <div v-if="testState" class="llm-test-result" :class="{ 'is-fail': !testState.ok }" role="status">
        <span class="llm-test-icon" aria-hidden="true">{{ testState.ok ? '✓' : '!' }}</span>
        <span>{{ testState.ok ? '上次测试：' : '测试失败：' }}{{ testState.message }}</span>
      </div>
    </el-form>

    <template #footer>
      <div class="llm-dialog-foot">
        <el-button
          :disabled="!isEdit || testing"
          :loading="testing"
          :title="isEdit ? '' : '保存配置后可测试连接'"
          @click="onTest"
        >
          测试连接
        </el-button>
        <div class="llm-dialog-foot-right">
          <el-button @click="visible = false">取消</el-button>
          <el-button class="btn-primary" :loading="saving" @click="onSubmit">保存配置</el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 大模型 provider 新增/编辑弹窗（MWS-SPEC-003 FR-LLM-003 / FR-LLM-004）
 *  - API Key：新增必填；编辑留空保持原值；不回显明文
 *  - 测试连接：仅编辑已保存配置可用；使用已保存的配置
 */
import { computed, reactive, ref, watch } from 'vue'
import { createLlmProvider, testLlmProvider, updateLlmProvider } from '../../api'
import { toast } from '../../utils/console'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  provider: { type: Object, default: null }
})

const emit = defineEmits(['update:modelValue', 'saved', 'tested'])

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const isEdit = computed(() => !!(props.provider && props.provider.id !== undefined && props.provider.id !== null))

const formRef = ref()
const saving = ref(false)
const testing = ref(false)
const testState = ref(null)

const form = reactive({
  name: '',
  baseUrl: '',
  apiKey: '',
  model: '',
  temperature: '0.8',
  maxTokens: '3000',
  timeoutSeconds: '90',
  enabled: true,
  isDefault: false
})

function truthy(value) {
  return value === true || value === 1 || value === '1'
}

function buildTestMessage(source) {
  if (!source) return ''
  if (truthy(source.lastTestOk)) {
    return '连接成功 · ' + (source.lastTestLatencyMs ?? 0) + ' ms · ' + (source.model || form.model || '') + ' 已响应'
  }
  if (source.lastTestMessage) return String(source.lastTestMessage)
  return '连接失败'
}

const apiKeyPlaceholder = computed(() =>
  isEdit.value ? '留空则保持原值' : '输入 API Key'
)

const apiKeyHint = computed(() => {
  if (isEdit.value) {
    const masked = (props.provider && props.provider.apiKeyMasked) || ''
    return '已保存' + (masked ? '（' + masked + '）' : '') + '；留空保持原值，不回显明文。'
  }
  return '保存后不可查看明文；列表仅显示末 4 位。'
})

function fillForm() {
  const data = props.provider || {}
  form.name = data.name || ''
  form.baseUrl = data.baseUrl || ''
  form.apiKey = ''
  form.model = data.model || ''
  form.temperature = data.temperature !== undefined && data.temperature !== null ? String(data.temperature) : '0.8'
  form.maxTokens = data.maxTokens !== undefined && data.maxTokens !== null ? String(data.maxTokens) : '3000'
  form.timeoutSeconds =
    data.timeoutSeconds !== undefined && data.timeoutSeconds !== null ? String(data.timeoutSeconds) : '90'
  form.enabled = data.enabled === undefined ? true : truthy(data.enabled)
  form.isDefault = truthy(data.isDefault)
  testState.value = data.lastTestAt
    ? { ok: truthy(data.lastTestOk), message: buildTestMessage(data) }
    : null
  if (formRef.value) formRef.value.clearValidate()
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) fillForm()
  }
)

function validateApiKey(rule, value, callback) {
  const text = String(value || '')
  if (!isEdit.value && !text.trim()) return callback(new Error('请输入 API Key'))
  if (text.length > 512) return callback(new Error('API Key 不能超过 512 位'))
  return callback()
}

function validateTemperature(rule, value, callback) {
  if (value === '' || value === null || value === undefined) return callback(new Error('请输入温度'))
  const n = Number(value)
  if (!Number.isFinite(n) || n < 0 || n > 2) return callback(new Error('温度需在 0 – 2 之间'))
  return callback()
}

function validateMaxTokens(rule, value, callback) {
  const n = Number(value)
  if (!Number.isInteger(n) || n < 256 || n > 8192) return callback(new Error('最大输出 tokens 需为 256–8192 的整数'))
  return callback()
}

function validateTimeout(rule, value, callback) {
  const n = Number(value)
  if (!Number.isInteger(n) || n < 5 || n > 180) return callback(new Error('超时需为 5–180 的整数秒'))
  return callback()
}

const rules = {
  name: [
    { required: true, message: '请输入名称', trigger: 'blur' },
    { max: 50, message: '名称不能超过 50 字', trigger: 'blur' }
  ],
  baseUrl: [
    { required: true, message: '请输入 Base URL', trigger: 'blur' },
    { max: 255, message: 'Base URL 不能超过 255 字', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (!/^https?:\/\/\S+$/i.test(String(value || '').trim())) {
          return callback(new Error('Base URL 需以 http:// 或 https:// 开头'))
        }
        return callback()
      },
      trigger: 'blur'
    }
  ],
  apiKey: [{ validator: validateApiKey, trigger: 'blur' }],
  model: [
    { required: true, message: '请输入模型名', trigger: 'blur' },
    { max: 100, message: '模型名不能超过 100 字', trigger: 'blur' }
  ],
  temperature: [{ validator: validateTemperature, trigger: 'blur' }],
  maxTokens: [{ validator: validateMaxTokens, trigger: 'blur' }],
  timeoutSeconds: [{ validator: validateTimeout, trigger: 'blur' }]
}

async function onSubmit() {
  if (saving.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const payload = {
    name: form.name.trim(),
    baseUrl: form.baseUrl.trim(),
    model: form.model.trim(),
    temperature: Number(form.temperature),
    maxTokens: Math.round(Number(form.maxTokens)),
    timeoutSeconds: Math.round(Number(form.timeoutSeconds)),
    enabled: !!form.enabled,
    isDefault: !!form.isDefault
  }
  const apiKey = String(form.apiKey || '').trim()
  if (apiKey) payload.apiKey = apiKey

  saving.value = true
  try {
    const id = props.provider && props.provider.id
    const data = isEdit.value
      ? await updateLlmProvider(id, payload)
      : await createLlmProvider(payload)
    emit('saved', data || null)
    visible.value = false
  } catch (error) {
    /* http.js 已提示后端 message（如校验失败） */
  } finally {
    saving.value = false
  }
}

async function onTest() {
  if (!isEdit.value || testing.value) return
  const id = props.provider.id
  testing.value = true
  try {
    const data = await testLlmProvider(id)
    if (data && typeof data === 'object') {
      const ok = truthy(data.lastTestOk)
      const message = buildTestMessage(data)
      testState.value = { ok, message: message || (ok ? '连接成功' : '连接失败') }
      emit('tested', data)
      toast(message || (ok ? '连接成功' : '连接失败'), ok ? 'success' : 'error')
    } else {
      testState.value = { ok: false, message: '连接失败' }
      toast('连接失败', 'error')
    }
  } catch (error) {
    const message = (error && error.message) || '连接失败'
    testState.value = { ok: false, message }
    toast(message, 'error')
  } finally {
    testing.value = false
  }
}
</script>
