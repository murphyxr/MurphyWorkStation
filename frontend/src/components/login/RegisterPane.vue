<template>
  <div class="pane-body reg-pane">
    <header class="card-head">
      <div class="eyebrow">CREATE ACCOUNT</div>
      <h2>创建工作账号</h2>
      <p class="sub">填写基本信息，邀请码由管理员发放</p>
    </header>

    <p v-if="alertMessage" class="alert" :class="'is-' + alertMessage.type" role="alert">
      <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor"
        stroke-width="2" aria-hidden="true">
        <circle cx="12" cy="12" r="9" />
        <path d="M12 7.5v6M12 16.6v.4" />
      </svg>
      <span>{{ alertMessage.text }}</span>
    </p>

    <form class="form reg-form" novalidate @submit.prevent="onSubmit">
      <div class="field">
        <label for="register-username">用户名</label>
        <div class="control" :class="{ 'is-error': errors.username }">
          <span class="ico" aria-hidden="true">
            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
              stroke-width="1.8">
              <circle cx="12" cy="8" r="3.6" />
              <path d="M4.5 20c0-3.6 3.4-5.6 7.5-5.6s7.5 2 7.5 5.6" />
            </svg>
          </span>
          <input id="register-username" ref="usernameInput" v-model="form.username" type="text"
            placeholder="3-50 个字符" autocomplete="username" :aria-invalid="!!errors.username"
            :aria-describedby="errors.username ? 'register-username-error' : null"
            @input="clearError('username')" />
        </div>
        <p v-if="errors.username" id="register-username-error" class="err">{{ errors.username }}</p>
      </div>

      <div class="field">
        <label for="register-email">邮箱</label>
        <div class="control" :class="{ 'is-error': errors.email }">
          <span class="ico" aria-hidden="true">
            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
              stroke-width="1.8">
              <rect x="3" y="5.5" width="18" height="13" rx="2.4" />
              <path d="M3.8 7l8.2 6 8.2-6" />
            </svg>
          </span>
          <input id="register-email" ref="emailInput" v-model="form.email" type="email"
            placeholder="name@example.com" autocomplete="email" :aria-invalid="!!errors.email"
            :aria-describedby="errors.email ? 'register-email-error' : null"
            @input="clearError('email')" />
        </div>
        <p v-if="errors.email" id="register-email-error" class="err">{{ errors.email }}</p>
      </div>

      <div class="field">
        <label for="register-invite">邀请码</label>
        <div class="control" :class="{ 'is-error': errors.inviteCode }">
          <span class="ico" aria-hidden="true">
            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
              stroke-width="1.8">
              <circle cx="8.2" cy="8.2" r="3.6" />
              <path d="M10.9 10.9 20 20M17 17l1.8-1.8M14.2 14.2l1.8-1.8" />
            </svg>
          </span>
          <input id="register-invite" ref="inviteInput" v-model="form.inviteCode" type="text"
            placeholder="请输入管理员发放的邀请码" autocomplete="off"
            :aria-invalid="!!errors.inviteCode"
            :aria-describedby="errors.inviteCode ? 'register-invite-error' : null"
            @input="clearError('inviteCode')" />
        </div>
        <p v-if="errors.inviteCode" id="register-invite-error" class="err">{{ errors.inviteCode }}</p>
      </div>

      <div class="field">
        <label for="register-password">密码</label>
        <div class="control" :class="{ 'is-error': errors.password }">
          <span class="ico" aria-hidden="true">
            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
              stroke-width="1.8">
              <rect x="4" y="10" width="16" height="10" rx="2.4" />
              <path d="M8 10V7.4a4 4 0 0 1 8 0V10" />
            </svg>
          </span>
          <input id="register-password" ref="passwordInput" v-model="form.password"
            :type="passwordType" placeholder="至少 6 位" autocomplete="new-password"
            :aria-invalid="!!errors.password"
            :aria-describedby="errors.password ? 'register-password-error' : null"
            @input="clearError('password')" />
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
        <p v-if="errors.password" id="register-password-error" class="err">{{ errors.password }}</p>
      </div>

      <div class="field">
        <label for="register-confirm">确认密码</label>
        <div class="control" :class="{ 'is-error': errors.confirmPassword }">
          <span class="ico" aria-hidden="true">
            <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor"
              stroke-width="1.8">
              <path d="M20 6.5 9.5 17 4 11.8" />
            </svg>
          </span>
          <input id="register-confirm" ref="confirmInput" v-model="form.confirmPassword"
            type="password" placeholder="再次输入密码" autocomplete="new-password"
            :aria-invalid="!!errors.confirmPassword"
            :aria-describedby="errors.confirmPassword ? 'register-confirm-error' : null"
            @input="clearError('confirmPassword')" />
        </div>
        <p v-if="errors.confirmPassword" id="register-confirm-error" class="err">{{ errors.confirmPassword }}</p>
      </div>

      <button class="btn is-submit" type="submit" :disabled="submitting" :aria-busy="submitting">
        {{ submitting ? '注 册 中' : '创 建 账 号' }}
      </button>

      <!-- FR-REG-001：切回登录面板 -->
      <button class="btn ghost" type="button" @click="emit('switch-login')">已有账号？去登录</button>
    </form>
  </div>
</template>

<script setup>
/**
 * 注册面板（FR-REG-001 ~ FR-REG-006）
 * 校验全部在前端完成，业务错误码以后端 errorCode 为准（message 优先展示）。
 */
import { computed, nextTick, reactive, ref } from 'vue'
import { register, normalizeError, NETWORK_ERROR_CODE } from '../../api/auth'

const emit = defineEmits(['registered', 'switch-login'])

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/
const USERNAME_MIN = 3
const USERNAME_MAX = 50
const INVITE_MAX = 64
const PASSWORD_MIN = 6

/** FR-REG-005 错误码兜底文案（§4.2.2） */
const ERROR_TEXT = {
  USERNAME_EXISTS: '用户名已存在',
  INVITE_INVALID: '邀请码无效',
  INVITE_EXPIRED: '邀请码已过期',
  INVITE_EXHAUSTED: '邀请码使用次数已达上限',
  VALIDATION_ERROR: '字段校验失败',
  RATE_LIMITED: '请求过于频繁，请稍后再试'
}

const fieldOrder = ['username', 'email', 'inviteCode', 'password', 'confirmPassword']
const usernameInput = ref(null)
const emailInput = ref(null)
const inviteInput = ref(null)
const passwordInput = ref(null)
const confirmInput = ref(null)
const fieldRefs = {
  username: usernameInput,
  email: emailInput,
  inviteCode: inviteInput,
  password: passwordInput,
  confirmPassword: confirmInput
}

const form = reactive({ username: '', email: '', inviteCode: '', password: '', confirmPassword: '' })
const errors = reactive({ username: '', email: '', inviteCode: '', password: '', confirmPassword: '' })

const submitting = ref(false)
const passwordVisible = ref(false)
const alertMessage = ref(null)

const passwordType = computed(() => (passwordVisible.value ? 'text' : 'password'))
const passwordToggleLabel = computed(() => (passwordVisible.value ? '隐藏密码' : '显示密码'))

function setAlert(type, text) {
  alertMessage.value = { type, text }
}

function clearError(field) {
  if (errors[field]) errors[field] = ''
  if (alertMessage.value && alertMessage.value.type === 'error') alertMessage.value = null
}

function focusField(field) {
  const target = fieldRefs[field]
  if (!target) return
  nextTick(() => {
    window.requestAnimationFrame(() => {
      if (target.value) target.value.focus()
    })
  })
}

/** FR-REG-002 / FR-REG-003 / FR-REG-004：字段校验 */
function validate() {
  const username = form.username.trim()
  const email = form.email.trim()
  const invite = form.inviteCode.trim()

  if (!username) errors.username = '请输入用户名'
  else if (username.length < USERNAME_MIN || username.length > USERNAME_MAX) {
    errors.username = '用户名长度需为 3-50 个字符'
  } else errors.username = ''

  if (email && !EMAIL_RE.test(email)) errors.email = '请输入正确的邮箱地址'
  else errors.email = ''

  if (!invite) errors.inviteCode = '请输入邀请码'
  else if (invite.length > INVITE_MAX) errors.inviteCode = '邀请码长度不能超过 64 个字符'
  else errors.inviteCode = ''

  if (!form.password) errors.password = '请输入密码'
  else if (form.password.length < PASSWORD_MIN) errors.password = '密码至少 6 位'
  else errors.password = ''

  if (!form.confirmPassword) errors.confirmPassword = '请再次输入密码'
  else if (form.confirmPassword !== form.password) errors.confirmPassword = '两次输入的密码不一致'
  else errors.confirmPassword = ''

  const invalid = fieldOrder.find((field) => errors[field])
  if (invalid) {
    focusField(invalid)
    return false
  }
  return true
}

function handleFailure(body) {
  if (body.code === NETWORK_ERROR_CODE) {
    setAlert('error', '网络异常，请稍后重试')
    return
  }
  // 优先展示后端 message，缺失时按 §4.2.2 错误码兜底
  setAlert('error', body.message || ERROR_TEXT[body.errorCode] || '注册失败，请稍后重试')
  if (body.errorCode === 'USERNAME_EXISTS') focusField('username')
  if (body.errorCode && body.errorCode.indexOf('INVITE_') === 0) focusField('inviteCode')
}

async function onSubmit() {
  if (submitting.value) return
  alertMessage.value = null
  if (!validate()) return

  submitting.value = true
  try {
    const body = await register({
      username: form.username.trim(),
      email: form.email.trim() || undefined,
      inviteCode: form.inviteCode.trim(),
      password: form.password
    })
    if (!body || body.code !== 0) {
      handleFailure(body || {})
      return
    }
    const username = (body.data && body.data.username) || form.username.trim()
    emit('registered', username)
  } catch (error) {
    handleFailure(normalizeError(error))
  } finally {
    submitting.value = false
  }
}
</script>
