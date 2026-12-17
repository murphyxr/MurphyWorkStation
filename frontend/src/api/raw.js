/**
 * 裸 axios 实例（无全局拦截器）
 *
 * 登录卡片的错误必须渲染在卡片内部（字段级提示 / 卡片轻提示），而
 * `api/http.js` 的拦截器会统一弹 ElMessage 并在 401 时跳转登录页，
 * 两者叠加会重复提示、且「用户名或密码错误」会被改写成「登录已过期」。
 * 因此 auth 相关接口走本实例，由组件自行处理响应体。
 */

import axios from 'axios'

const raw = axios.create({
  baseURL: '/api',
  timeout: 15000
})

export default raw
