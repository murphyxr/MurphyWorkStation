import http from './http'

export const fetchMe = () => http.get('/auth/me')

export const fetchUsers = (params) => http.get('/users', { params })
export const createUser = (data) => http.post('/users', data)
export const updateUser = (id, data) => http.put(`/users/${id}`, data)
export const removeUser = (id) => http.delete(`/users/${id}`)

/* ---------- 邀请码管理（MWS-SPEC-002 §4.2 / §4.3） ---------- */
export const fetchInviteCodes = (params) => http.get('/invite-codes', { params })
export const fetchInviteStats = () => http.get('/invite-codes/stats')
export const createInviteCode = (data) => http.post('/invite-codes', data)
export const updateInviteCodeStatus = (id, status) =>
  http.put(`/invite-codes/${id}/status`, { status })
export const removeInviteCode = (id) => http.delete(`/invite-codes/${id}`)

/* ---------- 平行人生选择器（MWS-SPEC-003 §4.2） ---------- */
// silent: 这些接口的错误由页面自行处理（静默回退 / 表单内展示），不弹全局 toast
export const fetchHorizonSuggestion = (data) =>
  http.post('/life/horizon-suggestion', data, { silent: true, timeout: 25000 })
export const createLifeExploration = (formData) =>
  http.post('/life/explorations', formData, { silent: true, timeout: 180000 })
export const fetchLifeExploration = (id) =>
  http.get(`/life/explorations/${id}`, { silent: true })
export const updateLifeTendency = (id, routeKey) =>
  http.put(`/life/explorations/${id}/tendency`, { routeKey }, { silent: true })

/* ---------- 管理端大模型 API（MWS-SPEC-003 §4.3） ---------- */
export const fetchLlmProviders = () => http.get('/llm-providers')
export const createLlmProvider = (data) => http.post('/llm-providers', data)
export const updateLlmProvider = (id, data) => http.put(`/llm-providers/${id}`, data)
export const removeLlmProvider = (id) => http.delete(`/llm-providers/${id}`)
export const testLlmProvider = (id) => http.post(`/llm-providers/${id}/test`, {}, { timeout: 40000 })
/** 弹窗内「先测试、后保存」：body 同表单字段，可选 id（编辑且 API Key 留空时用已保存 Key） */
export const testLlmProviderDraft = (payload) =>
  http.post('/llm-providers/test', payload, { timeout: 40000 })
