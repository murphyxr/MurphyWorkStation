<template>
  <div class="pane-body login-pane">
    <header class="card-head">
      <div class="eyebrow">SECURE ACCESS</div>
      <h2>欢迎回来</h2>
      <p class="sub">请使用你的工作站账号登录</p>
    </header>

    <p v-if="alertMessage" class="alert" :class="'is-' + alertMessage.type" role="alert">
      <svg v-if="alertMessage.type === 'error'" width="13" height="13" viewBox="0 0 24 24" fill="none"
        stroke="currentColor" stroke-width="2" aria-hidden="true">
        <circle cx="12" cy="12" r="9" />
        <path d="M12 7.5v6M12 16.6v.4" />
      </svg>
      <svg v-else width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor"
        stroke-width="2.4" aria-hidden="true">
        <path d="M20 6 9 17l-5-5" />
      </svg>
      <span>{{ alertMessage.text }}</span>
    </p>

    <form class="form" novalidate @submit.prevent="onSubmit">
      <div class="field">
        <label for="login-username">账号</label>
        <div class="control" :class="{ 'is-error': errors.username }">
          <span class="ico" aria-hidden="true">
            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
              stroke-width="1.8">
              <circle cx="12" cy="8" r="3.6" />
              <path d="M4.5 20c0-3.6 3.4-5.6 7.5-5.6s7.5 2 7.5 5.6" />
            </svg>
          </span>
          <input
            id="login-username"
            ref="usernameInput"
            v-model="form.username"
            type="text"
            placeholder="请输入用户名"
            autocomplete="username"
            :aria-invalid="!!errors.username"
            :aria-describedby="errors.username ? 'login-username-error' : null"
            @input="clearError('username')"
          />
        </div>
        <p v-if="errors.username" id="login-username-error" class="err">{{ errors.username }}</p>
      </div>

      <div class="field">
        <label for="login-password">密码</label>
        <div class="control" :class="{ 'is-error': errors.password }">
          <span class="ico" aria-hidden="true">
            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
              stroke-width="1.8">
              <rect x="4" y="10" width="16" height="10" rx="2.4" />
              <path d="M8 10V7.4a4 4 0 0 1 8 0V10" />
            </svg>
          </span>
          <input
            id="login-password"
            ref="passwordInput"
            v-model="form.password"
            :type="passwordType"
            placeholder="请输入密码"
            autocomplete="current-password"
            :aria-invalid="!!errors.password"
            :aria-describedby="errors.password ? 'login-password-error' : null"
            @input="clearError('password')"
          />
          <!-- FR-LGN-003：密码可见性切换，aria-label 同步更新 -->
          <button
            class="eye"
            type="button"
            :aria-label="passwordToggleLabel"
            :aria-pressed="passwordVisible"
            @click="passwordVisible = !passwordVisible"
          >
            <svg v-if="passwordVisible" width="17" height="17" viewBox="0 0 24 24" fill="none"
              stroke="currentColor" stroke-width="1.8" aria-hidden="true">
              <path d="M3 3l18 18" />
              <path d="M10.6 6.1A9.9 9.9 0 0 1 12 6c6 0 9.5 6 9.5 6a16 16 0 0 1-3.2 3.7" />
              <path d="M6.4 7.3A15.6 15.6 0 0 0 2.5 12s3.5 6 9.5 6a9.7 9.7 0 0 0 4.2-.9" />
              <path d="M9.9 9.9a3 3 0 0 0 4.2 4.2" />
            </svg>
            <svg v-else width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
              stroke-width="1.8" aria-hidden="true">
              <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z" />
              <circle cx="12" cy="12" r="2.8" />
            </svg>
          </button>
        </div>
        <p v-if="errors.password" id="login-password-error" class="err">{{ errors.password }}</p>
      </div>

      <div class="row-between">
        <label class="remember" for="login-remember">
          <input id="login-remember" v-model="remember" type="checkbox" />
          <span class="box" aria-hidden="true">
            <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke-width="4">
              <path d="M20 6L9 17l-5-5" />
            </svg>
          </span>
          记住登录状态
        </label>

        <button
          class="link"
          type="button"
          :aria-expanded="hintOpen"
          aria-controls="login-forgot-hint"
          @click="hintOpen = !hintOpen"
        >
          忘记密码？
        </button>
      </div>

      <p v-if="hintOpen" id="login-forgot-hint" class="hint">
        请联系工作站管理员重置密码，重置后会线下通知你。出于安全考虑，登录页不提供自助找回。
      </p>

      <button class="btn" type="submit" :disabled="submitting" :aria-busy="submitting">
        {{ submitting ? '登 录 中' : '登 录' }}
      </button>
    </form>
  </div>
</template>

<script setup>
/**
 * 登录面板（FR-LGN-001 ~ FR-LGN-007）
 * 表单外观全部自绘（CON-01），错误提示直接渲染在卡片内。
 */
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { login, normalizeError, NETWORK_ERROR_CODE } from '../../api/auth'
import { saveSession } from '../../utils/session'

const props = defineProps({
  /** 注册成功后回填的用户名（FR-REG-006） */
  prefillUsername: { type: String, default: '' }
})

const emit = defineEmits(['success'])

const router = useRouter()

const form = reactive({ username: '', password: '' })
const errors = reactive({ username: '', password: '' })

const remember = ref(false)
const submitting = ref(false)
const passwordVisible = ref(false)
const hintOpen = ref(false)
const alertMessage = ref(null)
const usernameInput = ref(null)
const passwordInput = ref(null)

const passwordType = computed(() => (passwordVisible.value ? 'text' : 'password'))
const passwordToggleLabel = computed(() => (passwordVisible.value ? '隐藏密码' : '显示密码'))

function setAlert(type, text) {
  alertMessage.value = { type, text }
}

function clearError(field) {
  if (errors[field]) errors[field] = ''
  if (alertMessage.value && alertMessage.value.type === 'error') alertMessage.value = null
}

function focusPassword() {
  nextTick(() => {
    window.requestAnimationFrame(() => {
      if (passwordInput.value) passwordInput.value.focus()
    })
  })
}

/** FR-LGN-002：必填校验，空提交不产生网络请求 */
function validate() {
  errors.username = form.username.trim() ? '' : '请输入用户名'
  errors.password = form.password ? '' : '请输入密码'
  if (errors.username) {
    nextTick(() => usernameInput.value && usernameInput.value.focus())
    return false
  }
  if (errors.password) {
    focusPassword()
    return false
  }
  return true
}

/** FR-LGN-004 处理分支 */
function handleFailure(body) {
  const code = body && body.code
  if (code === NETWORK_ERROR_CODE) {
    setAlert('error', '网络异常，请稍后重试')
    return
  }
  if (code === 401) {
    setAlert('error', body.message || '用户名或密码错误')
    form.password = ''
    focusPassword()
    return
  }
  if (code === 403) {
    setAlert('error', body.message || '该账号已被禁用，请联系管理员')
    return
  }
  setAlert('error', (body && body.message) || '登录失败，请稍后重试')
}

async function onSubmit() {
  if (submitting.value) return
  alertMessage.value = null
  if (!validate()) return

  submitting.value = true
  try {
    const body = await login({ username: form.username.trim(), password: form.password })
    if (!body || body.code !== 0) {
      handleFailure(body || {})
      return
    }
    const data = body.data || {}
    // FR-LGN-004 / FR-LGN-005：按「记住登录状态」选择存储位置
    saveSession({ token: data.token, user: data.user }, remember.value)
    emit('success', data.user)
    // FR-LGN-007（MWS-SPEC-002 修订）/ FR-HOME-001：登录成功跳转工作台 /
    router.push('/')
  } catch (error) {
    handleFailure(normalizeError(error))
  } finally {
    submitting.value = false
  }
}

/** FR-REG-006：注册成功回填用户名、切换到登录面板后聚焦密码框 */
watch(
  () => props.prefillUsername,
  (value) => {
    if (!value) return
    form.username = value
    form.password = ''
    errors.username = ''
    errors.password = ''
    setAlert('success', '账号创建成功，请登录')
    focusPassword()
  }
)
</script>
