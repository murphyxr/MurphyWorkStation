import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'
import { clearSession, getToken } from '../utils/session'

const http = axios.create({
  baseURL: '/api',
  timeout: 15000
})

/** 管理端深空主题的消息样式（console-ui.css 中按 .mws-message 作用域重绘，不影响登录页） */
const MESSAGE_CLASS = 'mws-message mws-theme'

/** 把统一响应体包装成带 code / errorCode 的 Error，供调用方按业务码分支 */
function apiError(body) {
  const message = (body && body.message) || '请求失败'
  const error = new Error(message)
  if (body && typeof body === 'object') {
    if (body.code !== undefined) error.code = body.code
    if (body.errorCode !== undefined) error.errorCode = body.errorCode
    error.payload = body
  }
  return error
}

http.interceptors.request.use((config) => {
  // FR-LGN-005：记住登录存 localStorage，否则存 sessionStorage
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && typeof body === 'object' && Object.prototype.hasOwnProperty.call(body, 'code')) {
      if (body.code === 0) {
        return body.data
      }
      const error = apiError(body)
      // silent: 由调用方自行处理错误（平行人生页面的静默回退 / 表单内错误），不弹全局提示
      if (!res.config.silent) {
        ElMessage.error({ message: error.message, customClass: MESSAGE_CLASS })
      }
      return Promise.reject(error)
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const silent = !!(error.config && error.config.silent)
    const message = (body && body.message) || error.message || '网络异常'

    if (status === 401) {
      clearSession()
      ElMessage.error({ message: '登录已过期，请重新登录', customClass: MESSAGE_CLASS })
      if (router.currentRoute.value.path !== '/login') {
        router.push('/login')
      }
      if (body && typeof body === 'object' && typeof body.code === 'number') {
        return Promise.reject(apiError(body))
      }
      return Promise.reject(apiError({ code: 401, message }))
    }

    if (!silent) {
      ElMessage.error({ message, customClass: MESSAGE_CLASS })
    }
    if (body && typeof body === 'object' && typeof body.code === 'number') {
      return Promise.reject(apiError(body))
    }
    const wrapped = new Error(message)
    wrapped.code = status || -1
    return Promise.reject(wrapped)
  }
)

export default http
