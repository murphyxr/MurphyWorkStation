<template>
  <!-- MWS-SPEC-003 FR-LLM-001 ~ FR-LLM-008：管理端大模型 API（仅 ADMIN） -->
  <section class="panel">
    <PageHead
      eyebrow="ADMIN · LLM PROVIDERS"
      title="大模型 API"
      subtitle="配置平行人生选择器使用的大模型接口，支持 OpenAI 兼容协议。"
    />

    <div class="llm-hint-bar">
      <span class="llm-pill cyan">调用顺序</span>
      <span><b>默认模型</b> 优先；失败时按列表顺序自动尝试下一个 <b>已启用</b> 的配置。修改后立即生效，无需重启。</span>
    </div>

    <div class="card toolbar">
      <div class="filters">
        <el-input
          v-model="keyword"
          class="search-input llm-search"
          placeholder="搜索名称 / 模型"
          clearable
        />
      </div>
      <el-button class="btn-primary" :icon="Plus" @click="openCreate">新增模型配置</el-button>
    </div>

    <div class="card table-card">
      <div class="table-wrap">
        <el-table v-loading="loading" class="llm-table" :data="filteredRows" height="100%" style="width: 100%">
          <el-table-column label="顺序" width="64">
            <template #default="{ row, $index }">
              <span class="llm-ord">{{ orderText(row, $index) }}</span>
            </template>
          </el-table-column>

          <el-table-column label="名称" width="190">
            <template #default="{ row }">
              <span class="llm-provider-name">
                {{ row.name }}
                <span v-if="isDefault(row)" class="llm-pill cyan">默认</span>
              </span>
            </template>
          </el-table-column>

          <el-table-column label="接口地址" width="210">
            <template #default="{ row }">
              <span class="llm-mono" :title="row.baseUrl">{{ row.baseUrl }}</span>
            </template>
          </el-table-column>

          <el-table-column label="模型" width="150">
            <template #default="{ row }">
              <span class="llm-mono" :title="row.model">{{ row.model }}</span>
            </template>
          </el-table-column>

          <el-table-column label="状态" width="104">
            <template #default="{ row }">
              <span class="tag" :class="isEnabled(row) ? 'success' : 'gray'">
                {{ isEnabled(row) ? '启用' : '已停用' }}
              </span>
            </template>
          </el-table-column>

          <el-table-column label="最近测试" width="108">
            <template #default="{ row }">
              <span v-if="hasTestSuccess(row)" class="llm-test-ok">{{ row.lastTestLatencyMs }} ms</span>
              <span v-else class="llm-test-none" :title="row.lastTestMessage || ''">—</span>
            </template>
          </el-table-column>

          <el-table-column label="操作" width="190">
            <template #default="{ row }">
              <button
                class="link-btn"
                type="button"
                :disabled="testingId !== null"
                @click="onTest(row)"
              >
                {{ testingId === row.id ? '测试中…' : '测试连接' }}
              </button>
              <button class="link-btn" type="button" @click="openEdit(row)">编辑</button>
              <button class="link-btn danger" type="button" @click="onDelete(row)">删除</button>
            </template>
          </el-table-column>

          <template #empty>
            <el-empty description="还没有模型配置" :image-size="60" />
          </template>
        </el-table>
      </div>

      <div class="llm-table-note">
        <span>API Key 加密保存，界面仅显示末 4 位，不写入日志。</span>
        <span>共 {{ rows.length }} 个配置 · {{ enabledCount }} 个启用</span>
      </div>
    </div>

    <LlmProviderDialog
      v-model="dialogVisible"
      :provider="editingProvider"
      @saved="onSaved"
      @tested="onTested"
    />
  </section>
</template>

<script setup>
/**
 * 大模型 API 管理页 /settings/llm-api（MWS-SPEC-003 FR-LLM-001 ~ FR-LLM-008）
 * 联网检索为后端内置能力，本页不提供任何检索配置入口。
 */
import { computed, onMounted, ref } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import PageHead from '../components/console/PageHead.vue'
import LlmProviderDialog from '../components/console/LlmProviderDialog.vue'
import {
  fetchLlmProviders,
  removeLlmProvider,
  testLlmProvider
} from '../api'
import { confirmAction, toast } from '../utils/console'

const loading = ref(false)
const rows = ref([])
const keyword = ref('')
const dialogVisible = ref(false)
const editingProvider = ref(null)
const testingId = ref(null)

function truthy(value) {
  return value === true || value === 1 || value === '1'
}

function isEnabled(row) {
  return truthy(row && row.enabled)
}

function isDefault(row) {
  return truthy(row && row.isDefault)
}

function hasTestSuccess(row) {
  return truthy(row && row.lastTestOk) && row && row.lastTestLatencyMs !== null && row.lastTestLatencyMs !== undefined
}

function orderText(row, index) {
  // 展示排序后的序号（01、02…），与设计稿一致
  return String(index + 1).padStart(2, '0')
}

function buildTestMessage(source) {
  if (!source) return ''
  if (truthy(source.lastTestOk)) {
    return '连接成功 · ' + (source.lastTestLatencyMs ?? 0) + ' ms · ' + (source.model || '') + ' 已响应'
  }
  if (source.lastTestMessage) return String(source.lastTestMessage)
  return '连接失败'
}

const sortedRows = computed(() =>
  rows.value
    .slice()
    .sort((a, b) => {
      const orderDiff = Number(a.sortOrder || 0) - Number(b.sortOrder || 0)
      return orderDiff !== 0 ? orderDiff : Number(a.id || 0) - Number(b.id || 0)
    })
)

const filteredRows = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  if (!text) return sortedRows.value
  return sortedRows.value.filter(
    (row) =>
      String(row.name || '').toLowerCase().includes(text) ||
      String(row.model || '').toLowerCase().includes(text)
  )
})

const enabledCount = computed(() => rows.value.filter((row) => isEnabled(row)).length)

async function loadData() {
  loading.value = true
  try {
    const data = await fetchLlmProviders()
    rows.value = Array.isArray(data) ? data : (data && Array.isArray(data.records) ? data.records : [])
  } catch (error) {
    /* http.js 已提示后端 message */
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingProvider.value = null
  dialogVisible.value = true
}

function openEdit(row) {
  editingProvider.value = row
  dialogVisible.value = true
}

function applyProviderUpdate(id, view) {
  if (!view || typeof view !== 'object') return
  rows.value = rows.value.map((row) => (row.id === id ? { ...row, ...view } : row))
}

function onSaved() {
  dialogVisible.value = false
  toast('保存成功')
  loadData()
}

function onTested(view) {
  if (view && typeof view === 'object' && view.id !== undefined) {
    applyProviderUpdate(view.id, view)
  } else {
    loadData()
  }
}

async function onTest(row) {
  if (testingId.value !== null) return
  testingId.value = row.id
  try {
    const data = await testLlmProvider(row.id)
    const view = data && typeof data === 'object' ? data : null
    if (view) applyProviderUpdate(row.id, view)
    const merged = view || row
    const ok = truthy(merged.lastTestOk)
    const message = buildTestMessage(merged)
    toast(message || (ok ? '连接成功' : '连接失败'), ok ? 'success' : 'error')
  } catch (error) {
    toast((error && error.message) || '测试失败', 'error')
  } finally {
    testingId.value = null
  }
}

async function onDelete(row) {
  try {
    await confirmAction('确定删除模型配置「' + (row.name || '') + '」吗？删除后不影响已生成的推演记录。', {
      title: '删除模型配置',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (error) {
    return
  }
  try {
    await removeLlmProvider(row.id)
  } catch (error) {
    return
  }
  toast('删除成功')
  loadData()
}

onMounted(loadData)
</script>
