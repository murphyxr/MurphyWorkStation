<template>
  <section class="panel">
    <PageHead
      eyebrow="ADMIN · INVITATIONS"
      title="邀请码管理"
      subtitle="生成、发放并管理用于注册的邀请码。"
    />

    <!-- FR-INV-002：5 个统计卡，数据来自后端 -->
    <InviteStats :stats="stats" />

    <div class="card toolbar">
      <div class="filters">
        <el-input
          v-model="keyword"
          class="search-input"
          placeholder="搜索邀请码 / 备注"
          clearable
          @keyup.enter="onSearch"
          @clear="onSearch"
        />
        <el-button class="btn-primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </div>
      <el-button class="btn-primary" :icon="Plus" @click="createVisible = true">新建邀请码</el-button>
    </div>

    <div class="card table-card">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" height="100%" style="width: 100%">
          <el-table-column prop="id" label="ID" width="64" align="center" />

          <el-table-column label="邀请码" width="220">
            <template #default="{ row }">
              <span class="code">{{ row.code }}</span>
              <button class="link-btn" type="button" @click="onCopy(row.code)">复制</button>
            </template>
          </el-table-column>

          <el-table-column label="已用 / 可用" width="150">
            <template #default="{ row }">
              <span class="usage">
                <span>{{ num(row.usedCount) }} / {{ num(row.maxUses) }}</span>
                <span class="bar"><i :style="{ width: usagePercent(row) }"></i></span>
              </span>
            </template>
          </el-table-column>

          <el-table-column label="过期时间" width="160">
            <template #default="{ row }">{{ formatExpire(row.expireAt) }}</template>
          </el-table-column>

          <!-- FR-INV-004：状态只展示后端 state，前端不用浏览器时间判断 -->
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <span class="tag" :class="stateMeta(row).cls">{{ stateMeta(row).label }}</span>
            </template>
          </el-table-column>

          <el-table-column label="备注" min-width="150">
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>

          <el-table-column label="创建时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>

          <el-table-column label="操作" width="120" align="center">
            <template #default="{ row }">
              <button
                class="link-btn"
                :class="{ dim: row.state !== 'DISABLED' }"
                type="button"
                @click="onToggle(row)"
              >
                {{ row.state === 'DISABLED' ? '启用' : '禁用' }}
              </button>
              <button class="link-btn danger" type="button" @click="onDelete(row)">删除</button>
            </template>
          </el-table-column>

          <template #empty>
            <el-empty description="暂无数据" :image-size="60" />
          </template>
        </el-table>
      </div>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          popper-class="mws-popper mws-theme"
          @change="onPageChange"
        />
      </div>
    </div>

    <InviteCreateDialog v-model="createVisible" @created="onCreated" />
    <InviteResultDialog v-model="resultVisible" :code="createdCode" @copy="onCopy" />
  </section>
</template>

<script setup>
/**
 * 邀请码管理（FR-INV-001 ~ FR-INV-007）
 * 统计卡 / 列表 / 创建 / 启用禁用 / 删除 / 复制。
 * 状态一律展示后端 state；创建、状态切换、删除后刷新列表与统计。
 */
import { onMounted, ref } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import PageHead from '../components/console/PageHead.vue'
import InviteStats from '../components/console/InviteStats.vue'
import InviteCreateDialog from '../components/console/InviteCreateDialog.vue'
import InviteResultDialog from '../components/console/InviteResultDialog.vue'
import { fetchInviteCodes, fetchInviteStats, removeInviteCode, updateInviteCodeStatus } from '../api'
import { confirmAction, toast } from '../utils/console'
import { copyText } from '../utils/clipboard'

/** FR-INV-004：state → 标签（圆点胶囊） */
const STATE_META = {
  AVAILABLE: { label: '可用', cls: 'success' },
  EXHAUSTED: { label: '已用完', cls: 'orange' },
  EXPIRED: { label: '已过期', cls: 'red' },
  DISABLED: { label: '已禁用', cls: 'gray' }
}
const UNKNOWN_STATE = { label: '未知', cls: 'gray' }

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')

const stats = ref({ total: 0, available: 0, exhausted: 0, expired: 0, disabled: 0 })
const createVisible = ref(false)
const resultVisible = ref(false)
const createdCode = ref('')

function stateMeta(row) {
  return STATE_META[row && row.state] || UNKNOWN_STATE
}

function num(value) {
  return value === null || value === undefined ? 0 : value
}

function usagePercent(row) {
  const max = Number(row && row.maxUses)
  const used = Number(row && row.usedCount)
  if (!max || max <= 0 || Number.isNaN(used)) return '0%'
  const percent = Math.max(0, Math.min(100, (used / max) * 100))
  return percent.toFixed(1) + '%'
}

function formatDateTime(value) {
  if (!value) return '—'
  const text = String(value).replace('T', ' ').trim()
  const match = text.match(/^(\d{4}-\d{2}-\d{2})[ ](\d{2}:\d{2})/)
  if (match) return match[1] + ' ' + match[2]
  return text
}

/** 过期时间为空显示「长期有效」（FR-INV-003） */
function formatExpire(value) {
  if (!value) return '长期有效'
  return formatDateTime(value)
}

let requestSeq = 0

async function loadData() {
  const seq = ++requestSeq
  loading.value = true
  try {
    const data =
      (await fetchInviteCodes({
        page: page.value,
        size: size.value,
        keyword: keyword.value.trim() || undefined
      })) || {}
    if (seq !== requestSeq) return
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (error) {
    if (seq !== requestSeq) return
    rows.value = []
    total.value = 0
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

async function loadStats() {
  try {
    const data = (await fetchInviteStats()) || {}
    stats.value = {
      total: num(data.total),
      available: num(data.available),
      exhausted: num(data.exhausted),
      expired: num(data.expired),
      disabled: num(data.disabled)
    }
  } catch (error) {
    /* http.js 拦截器已提示错误信息 */
  }
}

function refreshAll() {
  loadData()
  loadStats()
}

function onSearch() {
  page.value = 1
  loadData()
}

function onReset() {
  keyword.value = ''
  page.value = 1
  loadData()
}

function onPageChange(currentPage, pageSize) {
  page.value = currentPage
  size.value = pageSize
  loadData()
}

/** FR-INV-005：创建成功 → 关闭新建弹窗、展示结果（邀请码 + 复制）、刷新列表与统计 */
function onCreated(created) {
  createdCode.value = (created && created.code) || ''
  createVisible.value = false
  resultVisible.value = true
  refreshAll()
}

/** FR-INV-003 / FR-INV-003 复制：Clipboard API 优先，HTTP 下降级 */
async function onCopy(code) {
  const ok = await copyText(code)
  if (ok) {
    toast('已复制')
  } else {
    toast('复制失败，请手动复制邀请码', 'warning')
  }
}

/** FR-INV-006：启用 / 禁用（二次确认） */
async function onToggle(row) {
  const disabling = row.state !== 'DISABLED'
  try {
    await confirmAction(
      disabling
        ? '确定禁用邀请码「' + row.code + '」吗？禁用后将无法用于注册。'
        : '确定启用邀请码「' + row.code + '」吗？',
      {
        title: disabling ? '禁用邀请码' : '启用邀请码',
        confirmButtonText: disabling ? '禁用' : '启用',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch (error) {
    return
  }
  try {
    await updateInviteCodeStatus(row.id, disabling ? 0 : 1)
  } catch (error) {
    return
  }
  toast(disabling ? '已禁用' : '已启用')
  refreshAll()
}

/** FR-INV-007：删除（二次确认） */
async function onDelete(row) {
  try {
    await confirmAction('确定删除邀请码「' + row.code + '」吗？删除后不可恢复。', {
      title: '删除邀请码',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (error) {
    return
  }
  try {
    await removeInviteCode(row.id)
  } catch (error) {
    return
  }
  toast('删除成功')
  if (rows.value.length === 1 && page.value > 1) page.value -= 1
  refreshAll()
}

onMounted(refreshAll)
</script>
