<template>
  <section class="panel">
    <PageHead
      eyebrow="ADMIN · USERS"
      title="用户管理"
      subtitle="管理可访问工作站的成员、角色与状态。"
    />

    <div class="card toolbar">
      <div class="filters">
        <el-input
          v-model="keyword"
          class="search-input"
          placeholder="搜索用户名 / 昵称"
          clearable
          @keyup.enter="onSearch"
          @clear="onSearch"
        />
        <el-button class="btn-primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </div>
      <el-button class="btn-primary" :icon="Plus" @click="openCreate">新建用户</el-button>
    </div>

    <div class="card table-card">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" height="100%" style="width: 100%">
          <el-table-column prop="id" label="ID" width="64" align="center" />
          <el-table-column prop="username" label="用户名" width="130" />
          <el-table-column label="昵称" width="130">
            <template #default="{ row }">{{ row.nickname || '—' }}</template>
          </el-table-column>
          <el-table-column label="邮箱" min-width="180">
            <template #default="{ row }">{{ row.email || '—' }}</template>
          </el-table-column>
          <el-table-column label="角色" width="112" align="center">
            <template #default="{ row }">
              <span class="tag" :class="row.role === 'ADMIN' ? 'red' : 'gray'">{{ row.role }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="96" align="center">
            <template #default="{ row }">
              <span class="tag" :class="row.status === 1 ? 'success' : 'gray'">
                {{ row.status === 1 ? '启用' : '禁用' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="120" align="center">
            <template #default="{ row }">
              <button class="link-btn" type="button" @click="openEdit(row)">编辑</button>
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

    <!-- FR-USR-002：新建 / 编辑用户弹窗 -->
    <el-dialog
      v-model="dialogVisible"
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
            <div class="eyebrow">{{ editingId ? 'EDIT USER' : 'NEW USER' }}</div>
            <h2>{{ editingId ? '编辑用户' : '新建用户' }}</h2>
          </div>
          <button class="dialog-close" type="button" aria-label="关闭" @click="dialogVisible = false">
            ×
          </button>
        </div>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="82px" label-position="right">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="3-50 个字符" maxlength="50" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="editingId ? '留空则不修改密码' : '6-32 位'"
          />
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="显示名称" maxlength="50" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="name@example.com" />
        </el-form-item>
        <el-form-item label="角色" prop="role">
          <el-select v-model="form.role" style="width: 100%" popper-class="mws-popper mws-theme">
            <el-option label="普通用户 (USER)" value="USER" />
            <el-option label="管理员 (ADMIN)" value="ADMIN" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button class="btn-primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
/**
 * 用户管理（FR-USR-001 ~ FR-USR-003）
 * 功能从旧 Users.vue 迁移，视觉按 MWS-SPEC-002 §6.2 深空主题重做。
 */
import { onMounted, reactive, ref } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import PageHead from '../components/console/PageHead.vue'
import { createUser, fetchUsers, removeUser, updateUser } from '../api'
import { confirmAction, toast } from '../utils/console'

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')

const dialogVisible = ref(false)
const editingId = ref(null)
const formRef = ref()

const form = reactive({
  username: '',
  password: '',
  nickname: '',
  email: '',
  role: 'USER',
  status: 1
})

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 50, message: '长度需在 3-50 之间', trigger: 'blur' }
  ],
  password: [
    {
      validator: (rule, value, callback) => {
        if (!editingId.value && !value) {
          callback(new Error('请输入密码'))
        } else if (value && (value.length < 6 || value.length > 32)) {
          callback(new Error('密码长度需在 6-32 之间'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

function formatDateTime(value) {
  if (!value) return '—'
  const text = String(value).replace('T', ' ').trim()
  const match = text.match(/^(\d{4}-\d{2}-\d{2})[ ](\d{2}:\d{2})/)
  if (match) return match[1] + ' ' + match[2]
  return text
}

let requestSeq = 0

async function loadData() {
  const seq = ++requestSeq
  loading.value = true
  try {
    const data =
      (await fetchUsers({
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

function resetForm() {
  editingId.value = null
  form.username = ''
  form.password = ''
  form.nickname = ''
  form.email = ''
  form.role = 'USER'
  form.status = 1
  if (formRef.value) formRef.value.clearValidate()
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  resetForm()
  editingId.value = row.id
  form.username = row.username
  form.nickname = row.nickname || ''
  form.email = row.email || ''
  form.role = row.role || 'USER'
  form.status = row.status ?? 1
  dialogVisible.value = true
}

async function onSave() {
  if (saving.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  const payload = {
    username: form.username.trim(),
    nickname: form.nickname.trim(),
    email: form.email.trim(),
    role: form.role,
    status: form.status
  }
  if (form.password) payload.password = form.password

  try {
    if (editingId.value) {
      await updateUser(editingId.value, payload)
      toast('修改成功')
    } else {
      await createUser(payload)
      toast('创建成功')
    }
    dialogVisible.value = false
    loadData()
  } catch (error) {
    /* http.js 拦截器已提示错误信息 */
  } finally {
    saving.value = false
  }
}

async function onDelete(row) {
  try {
    await confirmAction('确定删除用户「' + row.username + '」吗？', {
      title: '删除确认',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch (error) {
    return
  }
  try {
    await removeUser(row.id)
    toast('删除成功')
    if (rows.value.length === 1 && page.value > 1) page.value -= 1
    loadData()
  } catch (error) {
    /* http.js 拦截器已提示错误信息（如：不能删除当前账号 / 内置 admin） */
  }
}

onMounted(loadData)
</script>
