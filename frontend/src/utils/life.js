/**
 * 平行人生选择器 · 前端工具（MWS-SPEC-003 FR-LIFE-011/013/015/017）
 *
 * 推演窗口：正整数 value + 单位 unit，总时长 1 分钟 – 30 年。
 * 换算按 spec：1 年 = 365 天，1 月 = 30 天。
 */

export const HORIZON_UNITS = ['MINUTE', 'HOUR', 'DAY', 'WEEK', 'MONTH', 'YEAR']

export const UNIT_LABELS = {
  MINUTE: '分钟',
  HOUR: '小时',
  DAY: '天',
  WEEK: '周',
  MONTH: '月',
  YEAR: '年'
}

/** 每个单位对应的分钟数（1 年 = 365 天，1 月 = 30 天） */
export const UNIT_MINUTES = {
  MINUTE: 1,
  HOUR: 60,
  DAY: 1440,
  WEEK: 10080,
  MONTH: 43200,
  YEAR: 525600
}

export const MAX_MINUTES = 30 * UNIT_MINUTES.YEAR

/** FR-LIFE-015 上限：分钟 15768000 / 小时 262800 / 天 10950 / 周 1564 / 月 365 / 年 30 */
export const DEFAULT_HORIZON = { value: 1, unit: 'YEAR' }

export const FOCUS_OPTIONS = ['事业', '学业', '关系', '生活', '财务', '健康', '其他']

export const MAX_PROBLEM_LENGTH = 500
export const MIN_PROBLEM_LENGTH = 10
export const MAX_BACKGROUND_LENGTH = 200
export const MAX_OPTION_LENGTH = 90
export const MIN_OPTIONS = 2
export const MAX_OPTIONS = 4

export const MAX_ATTACHMENTS = 3
export const MAX_ATTACHMENT_BYTES = 5 * 1024 * 1024
export const ATTACHMENT_EXTS = ['pdf', 'doc', 'docx', 'txt', 'md']
export const ATTACHMENT_ACCEPT = '.pdf,.doc,.docx,.txt,.md'

export const CUSTOM_HORIZON_REASON = '已改为自定义推演窗口。'
export const DISCLAIMER_TEXT = '以上为 AI 生成的假设性推演，并非预测。'

export function isHorizonUnit(unit) {
  return HORIZON_UNITS.indexOf(unit) !== -1
}

/** 某单位在 30 年上限下的最大整数值（取整，不超过 30 年） */
export function maxValueForUnit(unit) {
  const minutes = UNIT_MINUTES[unit]
  if (!minutes) return 1
  return Math.max(1, Math.floor(MAX_MINUTES / minutes))
}

/** 归一化 value 到 [1, maxValueForUnit(unit)]；非法输入回退 1 */
export function clampHorizonValue(value, unit) {
  const max = maxValueForUnit(unit)
  const n = Math.floor(Number(value))
  if (!Number.isFinite(n) || n < 1) return 1
  return Math.min(max, n)
}

/** 归一化整个窗口（非法单位回退 YEAR） */
export function normalizeHorizon(value, unit) {
  const safeUnit = isHorizonUnit(unit) ? unit : DEFAULT_HORIZON.unit
  return { value: clampHorizonValue(value, safeUnit), unit: safeUnit }
}

export function sameHorizon(a, b) {
  if (!a || !b) return false
  return Number(a.value) === Number(b.value) && a.unit === b.unit
}

/** 大号窗口值：例如「1 年」「10 分钟」 */
export function horizonLabel(horizon) {
  if (!horizon || !isHorizonUnit(horizon.unit)) return ''
  return horizon.value + ' ' + UNIT_LABELS[horizon.unit]
}

/** 服务端返回的 horizonValue / horizonUnit → 展示用 label */
export function horizonLabelFrom(value, unit) {
  return horizonLabel(normalizeHorizon(value, unit))
}

/** 选项字母：A/B/C/D */
export function optionLetter(index) {
  return String.fromCharCode(65 + index)
}

/** 日期/时间展示：'2026-12-17T17:30:06' → '2026-12-17 17:30' */
export function formatDateTime(value) {
  if (!value) return '—'
  const text = String(value).replace('T', ' ').trim()
  const match = text.match(/^(\d{4}-\d{2}-\d{2})[ ](\d{2}:\d{2})/)
  if (match) return match[1] + ' ' + match[2]
  return text
}

/** 来源日期：无日期显示「日期未知」，有则保留 YYYY-MM-DD */
export function formatSourceDate(value) {
  if (!value) return '日期未知'
  const text = String(value).trim()
  const match = text.match(/^(\d{4}-\d{2}-\d{2})/)
  if (match) return match[1]
  return text
}

/** 只允许 http/https 链接（FR-RESEARCH-006）；返回空串表示不可点击 */
export function safeHttpUrl(value) {
  if (!value) return ''
  const url = String(value).trim()
  return /^https?:\/\//i.test(url) ? url : ''
}

/** 补充材料前端校验：返回错误文案，空串表示通过 */
export function validateAttachment(file) {
  if (!file) return '无法解析该文件'
  const name = String(file.name || '')
  const ext = name.indexOf('.') >= 0 ? name.slice(name.lastIndexOf('.') + 1).toLowerCase() : ''
  if (ATTACHMENT_EXTS.indexOf(ext) === -1) return '仅支持 PDF / DOC / DOCX / TXT / MD 文件'
  if (file.size > MAX_ATTACHMENT_BYTES) return '单个文件不能超过 5MB'
  return ''
}
