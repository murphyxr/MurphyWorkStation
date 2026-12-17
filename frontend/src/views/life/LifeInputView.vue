<template>
  <!-- FR-LIFE-010 ~ FR-LIFE-019：写下岔路 -->
  <div class="life-app" :data-theme="theme">
    <LifeNav />

    <main>
      <section class="hero">
        <div class="container">
          <p class="hero-eyebrow">第 1 步</p>
          <h1>此刻，你站在哪个岔路口？</h1>
          <p class="hero-lead">写下难题，摆出选项。</p>
        </div>
      </section>

      <section class="compose">
        <div class="container compose-grid">
          <div class="sheet">
            <!-- 问题：必填，10–500 字 -->
            <div class="field">
              <div class="field-head">
                <label class="field-label" for="life-problem">问题</label>
                <span class="field-meta">{{ problem.length }} / 500</span>
              </div>
              <textarea
                id="life-problem"
                ref="problemInput"
                v-model="problem"
                class="input"
                maxlength="500"
                placeholder="说出你正在面对的选择"
              ></textarea>
            </div>

            <!-- 背景：选填，≤200 字 -->
            <div class="field">
              <div class="field-head">
                <label class="field-label" for="life-background">背景</label>
              </div>
              <input
                id="life-background"
                v-model="background"
                class="input"
                type="text"
                maxlength="200"
                placeholder="补充一两个关键条件"
              />
            </div>

            <!-- 选项：2–4 个，A–D -->
            <div class="field">
              <div class="field-head">
                <label class="field-label">选项</label>
                <span class="field-meta">{{ options.length }} 个</span>
              </div>
              <div class="options">
                <div v-for="(item, index) in options" :key="index" class="option-row">
                  <span class="option-key" aria-hidden="true">{{ letter(index) }}</span>
                  <input
                    :id="'life-option-' + index"
                    v-model="options[index]"
                    class="input"
                    type="text"
                    maxlength="90"
                    :placeholder="'写下选项 ' + letter(index)"
                    :aria-label="'选项 ' + letter(index)"
                  />
                  <button
                    class="option-remove"
                    type="button"
                    :aria-label="'删除选项 ' + letter(index)"
                    :disabled="options.length <= 2"
                    @click="removeOption(index)"
                  >
                    <svg viewBox="0 0 12 12" fill="none" stroke="currentColor" stroke-width="1.6"
                      stroke-linecap="round" aria-hidden="true"><path d="M2 2l8 8M10 2l-8 8" /></svg>
                  </button>
                </div>
              </div>
              <button
                class="add-option"
                type="button"
                :disabled="options.length >= 4"
                @click="addOption"
              >
                ＋ 添加选项
              </button>
            </div>

            <!-- 关注领域：单选 -->
            <div class="field" style="margin-bottom: 0">
              <div class="field-head">
                <label class="field-label">关注领域</label>
              </div>
              <div class="chips" role="radiogroup" aria-label="关注领域">
                <button
                  v-for="item in FOCUS_OPTIONS"
                  :key="item"
                  class="chip"
                  type="button"
                  role="radio"
                  :aria-checked="focus === item ? 'true' : 'false'"
                  @click="focus = item"
                >
                  {{ item }}
                </button>
              </div>
            </div>
          </div>

          <aside class="rail">
            <!-- 推演窗口 -->
            <div class="rail-card">
              <div class="rail-head">
                <span class="rail-label">推演窗口</span>
                <span v-if="showAiBadge" class="ai-badge">AI 建议</span>
              </div>
              <div class="window-main">
                <span class="window-value">{{ horizonText }}</span>
                <button
                  class="window-edit-toggle"
                  type="button"
                  :aria-expanded="editorOpen"
                  aria-controls="life-window-editor"
                  @click="editorOpen = !editorOpen"
                >
                  {{ editorOpen ? '收起' : '调整' }}
                </button>
              </div>
              <p v-if="reasonText" class="window-reason">{{ reasonText }}</p>
              <div v-if="editorOpen" id="life-window-editor" class="window-editor">
                <div class="window-stepper">
                  <button class="window-step" type="button" aria-label="减小推演窗口" @click="stepValue(-1)">−</button>
                  <input
                    ref="numberInput"
                    class="window-number"
                    type="text"
                    inputmode="numeric"
                    autocomplete="off"
                    :value="numberText"
                    :style="{ width: numberWidth }"
                    aria-label="推演窗口数值"
                    @input="onNumberInput"
                    @blur="onNumberBlur"
                    @keydown.enter.prevent="numberInput && numberInput.blur()"
                  />
                  <button class="window-step" type="button" aria-label="增大推演窗口" @click="stepValue(1)">+</button>
                </div>
                <div class="window-units" role="group" aria-label="推演窗口单位">
                  <button
                    v-for="unit in HORIZON_UNITS"
                    :key="unit"
                    class="window-unit-btn"
                    type="button"
                    :aria-pressed="horizon.unit === unit"
                    @click="setUnit(unit)"
                  >
                    {{ UNIT_LABELS[unit] }}
                  </button>
                </div>
              </div>
            </div>

            <!-- 补充材料：按次上传，不保存 -->
            <div class="rail-card">
              <div class="attachments-head">
                <div>
                  <div class="profile-title">补充材料</div>
                  <div class="profile-state">{{ files.length }} 份 · 本次有效，不保存</div>
                </div>
                <button class="attach-btn" type="button" @click="pickFiles">上传</button>
                <input
                  ref="fileInput"
                  class="sr-only"
                  type="file"
                  multiple
                  :accept="ATTACHMENT_ACCEPT"
                  aria-label="上传补充材料"
                  @change="onFilesPicked"
                />
              </div>
              <div class="file-list">
                <template v-if="files.length">
                  <div v-for="(file, index) in files" :key="file.name + '-' + index" class="file-item">
                    <span class="file-name">{{ file.name }}</span>
                    <button
                      class="file-remove"
                      type="button"
                      :aria-label="'移除 ' + file.name"
                      @click="removeFile(index)"
                    >
                      <svg viewBox="0 0 12 12" fill="none" stroke="currentColor" stroke-width="1.6"
                        stroke-linecap="round" aria-hidden="true" width="11" height="11"><path d="M2 2l8 8M10 2l-8 8" /></svg>
                    </button>
                  </div>
                </template>
                <div v-else class="file-empty">未附文件</div>
              </div>
              <p v-if="attachmentError" class="attachment-error" role="alert">{{ attachmentError }}</p>
            </div>

            <button class="generate" type="button" :disabled="submitting" @click="onGenerate">
              {{ submitting ? '正在推演…' : '生成平行人生' }}
            </button>
            <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>
          </aside>
        </div>
      </section>
      <LifeFooter />
    </main>
  </div>
</template>

<script setup>
/**
 * 写下岔路 /life（MWS-SPEC-003 FR-LIFE-010 ~ FR-LIFE-019）
 */
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import LifeNav from '../../components/life/LifeNav.vue'
import LifeFooter from '../../components/life/LifeFooter.vue'
import { useLifeTheme } from '../../composables/useLifeTheme'
import {
  ATTACHMENT_ACCEPT,
  CUSTOM_HORIZON_REASON,
  DEFAULT_HORIZON,
  FOCUS_OPTIONS,
  HORIZON_UNITS,
  MAX_ATTACHMENTS,
  MIN_OPTIONS,
  MAX_OPTIONS,
  MIN_PROBLEM_LENGTH,
  UNIT_LABELS,
  clampHorizonValue,
  horizonLabel,
  isHorizonUnit,
  maxValueForUnit,
  normalizeHorizon,
  optionLetter,
  sameHorizon,
  validateAttachment
} from '../../utils/life'
import { createLifeExploration, fetchHorizonSuggestion } from '../../api'

const router = useRouter()
const { theme } = useLifeTheme()

const problemInput = ref(null)
const numberInput = ref(null)
const fileInput = ref(null)

const problem = ref('')
const background = ref('')
const options = ref(['', '', ''])
const focus = ref('事业')
const files = ref([])
const attachmentError = ref('')

const horizon = ref({ ...DEFAULT_HORIZON })
const recommendation = ref(null)
const manualChanged = ref(false)
const editorOpen = ref(false)
const numberText = ref(String(DEFAULT_HORIZON.value))

const submitting = ref(false)
const formError = ref('')

const letter = optionLetter

const horizonText = computed(() => horizonLabel(horizon.value))
const sameAsRecommendation = computed(
  () => !!recommendation.value && sameHorizon(horizon.value, recommendation.value)
)
const showAiBadge = computed(() => sameAsRecommendation.value)
const reasonText = computed(() => {
  if (!recommendation.value) return ''
  return sameAsRecommendation.value ? recommendation.value.reason : CUSTOM_HORIZON_REASON
})
const numberWidth = computed(() => Math.max(1, String(numberText.value || '1').length) + 'ch')

/** 有效选项：去空白后非空 */
const validOptions = computed(() =>
  options.value.map((item) => String(item).trim()).filter((item) => item.length > 0)
)

function clearFormError() {
  formError.value = ''
}

function setHorizon(next, manual) {
  horizon.value = normalizeHorizon(next.value, next.unit)
  if (manual) manualChanged.value = true
}

/* ---------------- 选项 ---------------- */
function addOption() {
  if (options.value.length >= MAX_OPTIONS) return
  options.value.push('')
  nextTick(() => {
    const last = document.getElementById('life-option-' + (options.value.length - 1))
    if (last) last.focus()
  })
}

function removeOption(index) {
  if (options.value.length <= MIN_OPTIONS) return
  options.value.splice(index, 1)
}

/* ---------------- 推演窗口 ---------------- */
function stepValue(delta) {
  const next = clampHorizonValue(horizon.value.value + delta, horizon.value.unit)
  if (next === horizon.value.value) return
  setHorizon({ value: next, unit: horizon.value.unit }, true)
}

function setUnit(unit) {
  if (!isHorizonUnit(unit)) return
  if (unit === horizon.value.unit) return
  const clamped = clampHorizonValue(horizon.value.value, unit)
  setHorizon({ value: clamped, unit }, true)
}

function onNumberInput(event) {
  const raw = String(event.target.value || '').replace(/[^0-9]/g, '')
  if (raw !== event.target.value) event.target.value = raw
  numberText.value = raw
  if (!raw) return
  const max = maxValueForUnit(horizon.value.unit)
  let n = parseInt(raw, 10)
  if (n > max) {
    n = max
    event.target.value = String(n)
    numberText.value = String(n)
  }
  if (n >= 1) setHorizon({ value: n, unit: horizon.value.unit }, true)
}

function onNumberBlur() {
  const raw = String(numberText.value || '').replace(/[^0-9]/g, '')
  const n = parseInt(raw, 10)
  const next = clampHorizonValue(Number.isFinite(n) && n > 0 ? n : 1, horizon.value.unit)
  if (next !== horizon.value.value) {
    setHorizon({ value: next, unit: horizon.value.unit }, true)
  }
  numberText.value = String(horizon.value.value)
}

watch(horizon, (value) => {
  numberText.value = String(value.value)
})

/* ---------------- 场景分析（FR-LIFE-016） ---------------- */
const SUGGESTION_DEBOUNCE = 800
let suggestionTimer = 0
let suggestionSeq = 0
let disposed = false

function clearSuggestionTimer() {
  if (suggestionTimer) {
    window.clearTimeout(suggestionTimer)
    suggestionTimer = 0
  }
}

function applyFallback() {
  // 分析失败 / 未配置模型：保留默认 1 年，隐藏 AI 建议徽标，不阻断生成
  recommendation.value = null
  if (!manualChanged.value) {
    horizon.value = { ...DEFAULT_HORIZON }
  }
}

async function requestSuggestion() {
  const body = {
    problem: problem.value.trim(),
    background: background.value.trim(),
    focus: focus.value,
    options: validOptions.value
  }
  const seq = ++suggestionSeq
  try {
    const data = await fetchHorizonSuggestion(body)
    if (disposed || seq !== suggestionSeq) return
    const raw = data && data.recommendedHorizon
    if (
      !raw ||
      !isHorizonUnit(raw.unit) ||
      !Number.isInteger(raw.value) ||
      raw.value < 1 ||
      raw.value > maxValueForUnit(raw.unit)
    ) {
      applyFallback()
      return
    }
    recommendation.value = {
      value: raw.value,
      unit: raw.unit,
      reason: data && data.reason ? String(data.reason) : ''
    }
    if (!manualChanged.value) {
      horizon.value = { value: raw.value, unit: raw.unit }
    }
  } catch (error) {
    if (disposed || seq !== suggestionSeq) return
    applyFallback()
  }
}

function scheduleSuggestion() {
  clearSuggestionTimer()
  const ready =
    problem.value.trim().length >= MIN_PROBLEM_LENGTH && validOptions.value.length >= MIN_OPTIONS
  if (!ready) {
    suggestionSeq += 1
    recommendation.value = null
    return
  }
  suggestionTimer = window.setTimeout(() => {
    suggestionTimer = 0
    requestSuggestion()
  }, SUGGESTION_DEBOUNCE)
}

watch([problem, background, focus, options], scheduleSuggestion, { deep: true })
watch(
  [problem, background, options],
  () => {
    if (formError.value) formError.value = ''
  },
  { deep: true }
)

/* ---------------- 补充材料（按次上传，不保存） ---------------- */
function pickFiles() {
  if (fileInput.value) fileInput.value.click()
}

function onFilesPicked(event) {
  const input = event.target
  const picked = Array.prototype.slice.call(input.files || [])
  input.value = ''
  attachmentError.value = ''
  if (!picked.length) return

  let list = files.value.slice()
  for (let i = 0; i < picked.length; i += 1) {
    const file = picked[i]
    if (list.length >= MAX_ATTACHMENTS) {
      attachmentError.value = '最多上传 ' + MAX_ATTACHMENTS + ' 份材料'
      break
    }
    const invalid = validateAttachment(file)
    if (invalid) {
      attachmentError.value = invalid
      continue
    }
    list = list.concat(file)
  }
  files.value = list
}

function removeFile(index) {
  const list = files.value.slice()
  list.splice(index, 1)
  files.value = list
  attachmentError.value = ''
}

/* ---------------- 生成（FR-LIFE-018） ---------------- */
function validateForm() {
  const text = problem.value.trim()
  if (!text) {
    formError.value = '先写下你的问题'
    nextTick(() => {
      if (problemInput.value) problemInput.value.focus()
    })
    return false
  }
  if (text.length < MIN_PROBLEM_LENGTH) {
    formError.value = '问题至少写 ' + MIN_PROBLEM_LENGTH + ' 个字'
    nextTick(() => {
      if (problemInput.value) problemInput.value.focus()
    })
    return false
  }
  const valid = validOptions.value
  if (valid.length < MIN_OPTIONS) {
    formError.value = '至少写两个选项'
    nextTick(() => {
      const emptyIndex = options.value.findIndex((item) => !String(item).trim())
      const target = document.getElementById('life-option-' + (emptyIndex >= 0 ? emptyIndex : 0))
      if (target) target.focus()
    })
    return false
  }
  const seen = {}
  for (let i = 0; i < options.value.length; i += 1) {
    const text2 = String(options.value[i]).trim()
    if (!text2) continue
    if (seen[text2]) {
      formError.value = '两个选项不能完全相同'
      nextTick(() => {
        const target = document.getElementById('life-option-' + i)
        if (target) target.focus()
      })
      return false
    }
    seen[text2] = true
  }
  return true
}

async function onGenerate() {
  if (submitting.value) return
  formError.value = ''
  if (!validateForm()) return

  submitting.value = true
  try {
    const formData = new FormData()
    formData.append('problem', problem.value.trim())
    formData.append('background', background.value.trim())
    formData.append('focus', focus.value)
    validOptions.value.forEach((item) => formData.append('options', item))
    formData.append('horizonValue', String(horizon.value.value))
    formData.append('horizonUnit', horizon.value.unit)
    files.value.forEach((file) => formData.append('files', file))

    const data = await createLifeExploration(formData)
    if (!data || data.id === undefined || data.id === null) {
      formError.value = '生成失败，请稍后重试'
      return
    }
    router.push('/life/result/' + data.id)
  } catch (error) {
    formError.value = (error && error.message) || '生成失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

onBeforeUnmount(() => {
  disposed = true
  clearSuggestionTimer()
  suggestionSeq += 1
})
</script>
