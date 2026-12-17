<template>
  <!-- FR-LIFE-050 ~ FR-LIFE-051：路线详情 -->
  <div class="life-app" :data-theme="theme">
    <LifeNav />

    <main>
      <section v-if="fatalError" class="life-state">
        <div class="life-state-inner">
          <p class="life-state-eyebrow">路线详情</p>
          <h1>加载失败</h1>
          <p>{{ fatalError }}</p>
          <div class="life-state-actions">
            <button class="btn-quiet" type="button" @click="backToResult">返回三条路线</button>
            <button class="btn-pill" type="button" @click="load">重试</button>
          </div>
        </div>
      </section>

      <section v-else-if="loading || !exploration || !choice" class="life-state">
        <div class="life-state-inner">
          <div class="life-spinner" aria-hidden="true"></div>
          <p class="life-state-eyebrow">路线详情</p>
          <h1>正在加载…</h1>
        </div>
      </section>

      <template v-else>
        <section class="hero">
          <div class="container">
            <p class="hero-eyebrow">路线 {{ choice.option }}</p>
            <h1>{{ choice.name }}</h1>
            <p class="hero-question">{{ choice.tagline }}</p>
            <div class="hero-meta">
              <span>推演 {{ horizonText }}</span>
              <span v-if="attachmentCount > 0">已附 {{ attachmentCount }} 份材料</span>
              <span v-if="sourceCount > 0">联网检索 {{ sourceCount }} 个来源</span>
            </div>
          </div>
        </section>

        <section class="detail">
          <div class="container">
            <div class="detail-grid">
              <div class="panel">
                <h2>时间线</h2>
                <ol class="detail-timeline">
                  <li v-for="(item, index) in choice.timeline || []" :key="index">
                    <span class="when">{{ item.when }}</span>
                    <p>{{ item.what }}</p>
                  </li>
                </ol>
              </div>

              <div class="side-col">
                <div class="panel">
                  <h3>你会得到</h3>
                  <ul class="list">
                    <li v-for="(gain, index) in choice.gains || []" :key="index">{{ gain }}</li>
                  </ul>
                </div>
                <div class="panel">
                  <h3>你会付出</h3>
                  <ul class="list">
                    <li v-for="(cost, index) in choice.costs || []" :key="index">{{ cost }}</li>
                  </ul>
                </div>
              </div>
            </div>

            <div class="notes">
              <div class="note">
                <span>最大不确定</span>
                <p>{{ choice.uncertainty }}</p>
              </div>
              <div class="note">
                <span>适合你，如果</span>
                <p>{{ choice.suitsIf }}</p>
              </div>
              <div class="note">
                <span>7 天小实验</span>
                <p>{{ choice.experiment }}</p>
              </div>
            </div>

            <section v-if="sourcesVisible" class="sources" aria-labelledby="life-sources-title">
              <div class="sources-head">
                <h2 id="life-sources-title">参考来源</h2>
                <span class="sources-citation">
                  {{ citationIds.length ? '本路线引用' : '本路线未引用来源' }}
                  <span v-for="citation in citationIds" :key="citation" class="cite">{{ citation }}</span>
                </span>
              </div>
              <ol class="source-list">
                <li v-for="source in sources" :key="source.id" class="source-item">
                  <span class="source-id">{{ source.id }}</span>
                  <div class="source-main">
                    <a
                      v-if="safeHttpUrl(source.url)"
                      class="source-link"
                      :href="safeHttpUrl(source.url)"
                      target="_blank"
                      rel="noopener noreferrer"
                    >{{ source.title || source.url }}</a>
                    <span v-else class="source-title-plain">{{ source.title || '未命名来源' }}</span>
                    <p class="source-meta">
                      {{ source.publisher || '未知来源' }} · {{ formatSourceDate(source.publishedAt) }}
                    </p>
                  </div>
                </li>
              </ol>
            </section>

            <p v-if="tendencyError" class="form-error cta-error" role="alert">{{ tendencyError }}</p>

            <div class="detail-actions">
              <button class="btn-quiet" type="button" @click="backToResult">返回三条路线</button>
              <button
                class="btn-pill"
                type="button"
                :disabled="saved || saving"
                @click="onSave"
              >
                {{ saveLabel }}
              </button>
            </div>

            <p class="disclaimer">以上为 AI 生成的假设性推演，并非预测。</p>
          </div>
        </section>
      </template>
      <LifeFooter />
    </main>
  </div>
</template>

<script setup>
/**
 * 路线详情 /life/detail/:id/:routeKey（MWS-SPEC-003 FR-LIFE-050 / FR-LIFE-051）
 * 非所有者 / 不存在的推演 → 回 /life；routeKey 不在结果内 → 回结果页。
 */
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import LifeNav from '../../components/life/LifeNav.vue'
import LifeFooter from '../../components/life/LifeFooter.vue'
import { useLifeTheme } from '../../composables/useLifeTheme'
import { fetchLifeExploration, updateLifeTendency } from '../../api'
import {
  formatSourceDate,
  horizonLabelFrom,
  safeHttpUrl
} from '../../utils/life'

const route = useRoute()
const router = useRouter()
const { theme } = useLifeTheme()

const exploration = ref(null)
const loading = ref(true)
const fatalError = ref('')
const saved = ref(false)
const saving = ref(false)
const tendencyError = ref('')

let seq = 0
let disposed = false

const id = computed(() => String(route.params.id || ''))
const routeKey = computed(() => String(route.params.routeKey || ''))
const choices = computed(() => {
  const result = exploration.value && exploration.value.result
  return result && Array.isArray(result.choices) ? result.choices : []
})
const choice = computed(() => choices.value.find((item) => item.option === routeKey.value) || null)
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
const researchSucceeded = computed(
  () => !!exploration.value && exploration.value.researchStatus === 'SUCCEEDED'
)
const sourcesVisible = computed(() => researchSucceeded.value && sources.value.length > 0)
const sourceCount = computed(() => (sourcesVisible.value ? sources.value.length : 0))
const citationIds = computed(() => {
  const raw = choice.value && Array.isArray(choice.value.citations) ? choice.value.citations : []
  const ids = sources.value.map((item) => item.id)
  return raw.filter((item) => ids.indexOf(item) !== -1)
})
const saveLabel = computed(() => (saving.value ? '保存中…' : saved.value ? '已记下' : '记下这个倾向'))

function backToResult() {
  router.push('/life/result/' + id.value)
}

function start() {
  seq += 1
  exploration.value = null
  loading.value = true
  fatalError.value = ''
  saved.value = false
  saving.value = false
  tendencyError.value = ''
  load()
}

async function load() {
  const current = ++seq
  const targetId = id.value
  const targetKey = routeKey.value
  loading.value = true
  fatalError.value = ''
  try {
    const data = await fetchLifeExploration(targetId)
    if (disposed || current !== seq) return
    if (!data) {
      router.replace('/life')
      return
    }
    // 未完成 / 失败 / 危机状态统一回结果页查看
    if (data.status !== 'SUCCEEDED') {
      router.replace('/life/result/' + targetId)
      return
    }
    const list = data.result && Array.isArray(data.result.choices) ? data.result.choices : []
    if (!list.some((item) => item.option === targetKey)) {
      router.replace('/life/result/' + targetId)
      return
    }
    exploration.value = data
    saved.value = data.chosenRoute === targetKey
    loading.value = false
  } catch (error) {
    if (disposed || current !== seq) return
    const code = error && error.code
    const errorCode = error && error.errorCode
    if (code === 403 || code === 404 || errorCode === 'FORBIDDEN' || errorCode === 'LIFE_NOT_FOUND') {
      router.replace('/life')
      return
    }
    if (code === 401 || errorCode === 'UNAUTHORIZED') return
    loading.value = false
    fatalError.value = (error && error.message) || '加载失败，请稍后重试'
  }
}

async function onSave() {
  if (saved.value || saving.value) return
  tendencyError.value = ''
  saving.value = true
  try {
    const data = await updateLifeTendency(id.value, routeKey.value)
    if (data && typeof data === 'object') {
      exploration.value = { ...exploration.value, ...data }
    } else if (exploration.value) {
      exploration.value = { ...exploration.value, chosenRoute: routeKey.value }
    }
    saved.value = true
  } catch (error) {
    tendencyError.value = (error && error.message) || '保存失败，请稍后重试'
  } finally {
    saving.value = false
  }
}

watch([id, routeKey], start, { immediate: true })

onBeforeUnmount(() => {
  disposed = true
  seq += 1
})
</script>
