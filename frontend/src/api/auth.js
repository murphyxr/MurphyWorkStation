/**
 * 登录模块接口（MWS-SPEC-001 §4.2）
 *
 * 统一响应体：{ code, message, data, errorCode? }
 *   code === 0 成功，其余失败；失败时优先展示 message，缺省时按 errorCode 兜底。
 *
 * 这里返回完整响应体（而不是 data），因为登录/注册需要区分 401 / 403 以及
 * USERNAME_EXISTS / INVITE_* 等业务错误码，不能像普通查询一样只看成功分支。
 */

import raw from './raw'

/** 网络层错误（超时 / 断网 / 无响应）的归一化 code */
export const NETWORK_ERROR_CODE = -1

function unwrap(request) {
  return request.then((response) => response.data)
}

/** POST /api/auth/login  { username, password } → { token, user } */
export function login(payload) {
  return unwrap(raw.post('/auth/login', payload))
}

/** POST /api/auth/register  { username, email, inviteCode, password } → { id, username } */
export function register(payload) {
  return unwrap(raw.post('/auth/register', payload))
}

/**
 * @typedef {Object} Weather  `GET /api/weather` 的 data（§4.2.3；v1.2.0 起地点改为按 IP 定位，见 FR-WTH-004）
 * @property {string} city               地点名，如「北京」；locationSource 为 default 时为服务端默认城市
 * @property {'ip'|'default'} locationSource  ip = 按访问者 IP 定位；default = 定位失败回退默认城市
 * @property {number} latitude           实际取天气所用的纬度，如 39.9075
 * @property {number} longitude          实际取天气所用的经度，如 116.397
 * @property {string} condition          天气状况，如「晴」
 * @property {number} temp               当前温度
 * @property {number} high               最高温
 * @property {number} low                最低温
 * @property {number} feelsLike          体感温度
 * @property {number} humidity           湿度（%）
 * @property {string} aqi                空气质量，如「优」
 * @property {string} clothingTip        穿衣建议
 * @property {string} updatedAt          数据更新时间（ISO 8601）
 */

/**
 * GET /api/weather → { code, message, data: Weather }
 * 失败按 FR-WTH-003 降级（数值位显示 --，不弹窗）；定位规则见 FR-WTH-004。
 */
export function fetchWeather() {
  return unwrap(raw.get('/weather'))
}

/**
 * 把 axios 异常规整成统一响应体形状，便于组件用同一套分支处理：
 *  - HTTP 2xx 但 code !== 0：axios 不抛错，组件直接读 body.code
 *  - HTTP 4xx/5xx 且响应体带 code：原样透传
 *  - HTTP 4xx/5xx 且响应体为空：{ code: status }
 *  - 无响应（超时 / 断网）：{ code: NETWORK_ERROR_CODE }
 */
export function normalizeError(error) {
  const response = error && error.response
  const body = response && response.data
  if (body && typeof body === 'object' && typeof body.code === 'number') return body
  if (response) return { code: response.status || 500, message: '', errorCode: '' }
  return { code: NETWORK_ERROR_CODE, message: '', errorCode: '' }
}
