<template>
  <!-- FR-LIFE-040 ~ FR-LIFE-046：三条路线 -->
  <div class="life-app" :data-theme="theme">
    <LifeNav />

    <main>
      <!-- 网络失败且没有数据 -->
      <section v-if="fatalError" class="life-state">
        <div class="life-state-inner">
          <p class="life-state-eyebrow">推演结果</p>
          <h1>加载失败</h1>
          <p>{{ fatalError }}</p>
          <div class="life-state-actions">
            <button class="btn-quiet" type="button" @click="goInput">回到岔路口</button>
            <button class="btn-pill" type="button" @click="reload">重试</button>
          </div>
        </div>
      </section>

      <!-- PENDING / RUNNING：轮询加载态 -->
      <section v-else-if="!exploration || isPending" class="life-state">
        <div class="life-state-inner">
          <div class="life-spinner" aria-hidden="true"></div>
          <p class="life-state-eyebrow">推演结果</p>
          <h1>{{ loadingTitle }}</h1>
          <p>通常需要几十秒，请稍候。完成后会在这里展示三条路线。</p>
        </div>
      </section>

      <!-- FAILED -->
      <section v-else-if="status === 'FAILED'" class="life-state">
        <div class="life-state-inner">
          <p class="life-state-eyebrow">推演结果</p>
          <h1>这次推演没有成功</h1>
          <p>{{ failureMessage }}</p>
          <div class="life-state-actions">
            <button class="btn-quiet" type="button" @click="goInput">返回修改</button>
          </div>
        </div>
      </section>

      <!-- BLOCKED：危机关心文案 -->
      <section v-else-if="status === 'BLOCKED'" class="life-state">
        <div class="life-state-inner">
          <p class="life-state-eyebrow">推演结果</p>
          <h1>先停一下</h1>
          <p>{{ blockedMessage }}</p>
          <p class="state-hint">如果你正处在危险中，请及时联系身边信任的人，或当地紧急求助渠道。</p>
          <div class="life-state-actions">
            <button class="btn-quiet" type="button" @click="goInput">回到岔路口</button>
          </div>
        </div>
      </section>

      <!-- SUCCEEDED 但结果为空 -->
      <section v-else-if="status === 'SUCCEEDED' && !choices.length" class="life-state">
        <div class="life-state-inner">
          <p class="life-state-eyebrow">推演结果</p>
          <h1>没有可展示的路线</h1>
          <p>这次推演的结果为空，请回到岔路口重新生成。</p>
          <div class="life-state-actions">
            <button class="btn-quiet" type="button" @click="goInput">返回修改</button>
          </div>
        </div>
      </section>

      <template v-else-if="status === 'SUCCEEDED'">
        <section class="hero">
          <div class="container">
            <p class="hero-eyebrow">推演结果</p>
            <h1>同一个岔路口，{{ futureCount }} 种未来。</h1>
            <p class="hero-question">{{ exploration.problem }}</p>
            <div class="hero-meta">
              <span>推演 {{ horizonText }}</span>
              <span v-if="attachmentCount > 0">已附 {{ attachmentCount }} 份材料</span>
              <span v-if="sourceCount > 0">联网检索 {{ sourceCount }} 个来源</span>
            </div>
          </div>
        </section>

        <section class="results">
          <div class="container">
            <div
              class="route-grid"
              role="radiogroup"
              aria-label="选择你倾向的路线"
              :style="{ '--route-cols': Math.min(Math.max(choices.length, 1), 3) }"
            >
              <article
                v-for="choice in choices"
                :key="choice.option"
                class="route"
                role="radio"
                tabindex="0"
                :aria-checked="selectedKey === choice.option ? 'true' : 'false'"
                :aria-label="choice.name"
                @click="onSelect(choice.option)"
                @keydown="onCardKeydown($event, choice.option)"
              >
                <div class="route-head">
                  <span class="route-code">{{ choice.option }}</span>
                  <h3 class="route-name">{{ choice.name }}</h3>
                  <span class="route-check" aria-hidden="true">
                    <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="2.2"
                      stroke-linecap="round" stroke-linejoin="round"><path d="M3 8.5l3.2 3.2L13 4.5" /></svg>
                  </span>
                </div>
                <p class="route-tagline">{{ choice.tagline }}</p>

                <ol class="milestones">
                  <li v-for="(milestone, index) in choice.timeline || []" :key="index">
                    <span class="when">{{ milestone.when }}</span>
                    <span class="what">{{ milestone.what }}</span>
                  </li>
                </ol>

                <dl class="ledger">
                  <div class="ledger-row">
                    <dt>得到</dt>
                    <dd>{{ (choice.gains || []).join(' · ') }}</dd>
                  </div>
                  <div class="ledger-row">
                    <dt>代价</dt>
                    <dd>{{ (choice.costs || []).join(' · ') }}</dd>
                  </div>
                </dl>

                <p class="uncertainty"><span>不确定</span>{{ choice.uncertainty }}</p>

                <button class="route-detail" type="button" @click.stop="openDetail(choice.option)">
                  查看详情
                  <svg viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.8"
                    stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 3.5L10.5 8 6 12.5" /></svg>
                </button>
              </article>
            </div>

            <p class="reflection">你会选哪一条？</p>

            <p v-if="tendencyError" class="form-error cta-error" role="alert">{{ tendencyError }}</p>

            <div class="cta-row">
              <button class="btn-quiet" type="button" @click="goInput">回到岔路口</button>
              <button
                class="btn-pill"
                type="button"
                :disabled="saved || saving || !selectedKey"
                @click="onSaveTendency"
              >
                {{ saveLabel }}
              </button>
            </div>

            <p class="disclaimer">以上为 AI 生成的假设性推演，并非预测。</p>
          </div>
        </section>
      </template>

      <!-- 其他未知状态（不应出现）兜底 -->
      <section v-else class="life-state">
        <div class="life-state-inner">
          <p class="life-state-eyebrow">推演结果</p>
          <h1>暂时无法展示</h1>
          <p>请稍后重试，或回到岔路口重新生成。</p>
          <div class="life-state-actions">
            <button class="btn-quiet" type="button" @click="goInput">回到岔路口</button>
          </div>
        </div>
      </section>
      <LifeFooter />
    </main>
  </div>
</template>

<script setup>
/**
 * 三条路线 /life/result/:id（MWS-SPEC-003 FR-LIFE-040 ~ FR-LIFE-046）
 * 约 2s 轮询直到终态；所有权由后端校验（403 时静默回到 /life）。
 */
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import LifeNav from '../../components/life/LifeNav.vue'
import LifeFooter from '../../components/life/LifeFooter.vue'
import { useLifeTheme } from '../../composables/useLifeTheme'
import { fetchLifeExploration, updateLifeTendency } from '../../api'
import { horizonLabelFrom } from '../../utils/life'

const route = useRoute()
const router = useRouter()
const { theme } = useLifeTheme()

const POLL_INTERVAL = 2000
const DEFAULT_BLOCKED_MESSAGE =
  '我们注意到你可能正经历一些艰难的时刻。请先照顾好自己，试着联系身边信任的人；如果你正处在危险中，请及时联系当地紧急求助渠道。'

const exploration = ref(null)
const loading = ref(true)
const fatalError = ref('')
const selectedKey = ref('')
const saved = ref(false)
const saving = ref(false)
const tendencyError = ref('')

let initialized = false
let timer = 0
let seq = 0
let disposed = false

const id = computed(() => String(route.params.id || ''))
const status = computed(() => (exploration.value && exploration.value.status) || '')
const isPending = computed(() => status.value === 'PENDING' || status.value === 'RUNNING')
const choices = computed(() => {
  const result = exploration.value && exploration.value.result
  return result && Array.isArray(result.choices) ? result.choices : []
})
const futureCount = computed(() => {
  // FR-LIFE-040：N = 选项数
  const options = exploration.value && Array.isArray(exploration.value.options) ? exploration.value.options : []
  if (options.length) return options.length
  return choices.value.length
})
const horizonText = computed(() =>
  exploration.value
    ? horizonLabelFrom(exploration.value.horizonValue, exploration.value.horizonUnit)
    : ''
)
const attachmentCount = computed(() => Number((exploration.value && exploration.value.attachmentCount) || 0))
const sources = computed(() => {
  const research = exploration.value && exploration.value.research
  return research && Array.isArray(research.sources) ? research.sources : []
})
const sourceCount = computed(() =>
  exploration.value && exploration.value.researchStatus === 'SUCCEEDED' ? sources.value.length : 0
)
const loadingTitle = computed(() => {
  if (status.value === 'RUNNING') return '正在推演…'
  return loading.value && !exploration.value ? '正在加载…' : '正在检索资料…'
})
const failureMessage = computed(
  () => (exploration.value && exploration.value.errorMessage) || '这次推演没有成功，请重试。'
)
const blockedMessage = computed(() => {
  const data = exploration.value || {}
  const result = data.result || {}
  return data.errorMessage || result.message || DEFAULT_BLOCKED_MESSAGE
})
const saveLabel = computed(() => (saving.value ? '保存中…' : saved.value ? '已记下' : '记下我的倾向'))

function clearTimer() {
  if (timer) {
    window.clearTimeout(timer)
    timer = 0
  }
}

function schedulePoll() {
  clearTimer()
  timer = window.setTimeout(() => {
    timer = 0
    if (disposed) return
    load(true)
  }, POLL_INTERVAL)
}

function syncSelection() {
  if (initialized) return
  if (status.value !== 'SUCCEEDED') return
  const keys = choices.value.map((item) => item.option)
  const chosen = exploration.value && exploration.value.chosenRoute
  if (chosen && keys.indexOf(chosen) !== -1) {
    selectedKey.value = chosen
    saved.value = true
  } else {
    selectedKey.value = keys[0] || ''
    saved.value = false
  }
  initialized = true
}

async function load(polling) {
  const current = ++seq
  if (!polling) loading.value = true
  try {
    const data = await fetchLifeExploration(id.value)
    if (disposed || current !== seq) return
    exploration.value = data || null
    loading.value = false
    fatalError.value = ''
    if (isPending.value) {
      schedulePoll()
    } else {
      clearTimer()
      syncSelection()
    }
  } catch (error) {
    if (disposed || current !== seq) return
    const code = error && error.code
    const errorCode = error && error.errorCode
    if (code === 403 || code === 404 || errorCode === 'FORBIDDEN' || errorCode === 'LIFE_NOT_FOUND') {
      clearTimer()
      router.replace('/life')
      return
    }
    if (code === 401 || errorCode === 'UNAUTHORIZED') {
      clearTimer()
      return
    }
    loading.value = false
    if (!exploration.value) {
      fatalError.value = (error && error.message) || '加载失败，请稍后重试'
      clearTimer()
    } else if (isPending.value) {
      schedulePoll()
    }
  }
}

function reload() {
  fatalError.value = ''
  loading.value = true
  load(false)
}

function start() {
  clearTimer()
  seq += 1
  exploration.value = null
  loading.value = true
  fatalError.value = ''
  initialized = false
  selectedKey.value = ''
  saved.value = false
  saving.value = false
  tendencyError.value = ''
  load(false)
}

function goInput() {
  router.push('/life')
}

function onSelect(key) {
  if (!key || key === selectedKey.value) return
  selectedKey.value = key
  saved.value = false
  tendencyError.value = ''
}

function onCardKeydown(event, key) {
  if (event.target !== event.currentTarget) return
  if (event.key !== 'Enter' && event.key !== ' ') return
  event.preventDefault()
  onSelect(key)
}

function openDetail(key) {
  router.push('/life/detail/' + id.value + '/' + key)
}

async function onSaveTendency() {
  if (saved.value || saving.value || !selectedKey.value) return
  tendencyError.value = ''
  saving.value = true
  try {
    const data = await updateLifeTendency(id.value, selectedKey.value)
    if (data && typeof data === 'object') {
      exploration.value = { ...exploration.value, ...data }
    } else if (exploration.value) {
      exploration.value = { ...exploration.value, chosenRoute: selectedKey.value }
    }
    saved.value = true
  } catch (error) {
    tendencyError.value = (error && error.message) || '保存失败，请稍后重试'
  } finally {
    saving.value = false
  }
}

watch(
  id,
  () => {
    start()
  },
  { immediate: true }
)

onBeforeUnmount(() => {
  disposed = true
  clearTimer()
  seq += 1
})

</script>
