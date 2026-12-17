/**
 * 平行人生选择器 · 主题（浅色默认 / 深色）
 *
 * 只作用于 `.life-app` 容器上的 `data-theme`，不修改 html/body，
 * 不影响登录页与深空管理端。选择记忆在 localStorage。
 */
import { ref } from 'vue'

const STORAGE_KEY = 'mws-life-theme'

function readStoredTheme() {
  try {
    return window.localStorage.getItem(STORAGE_KEY) === 'dark' ? 'dark' : 'light'
  } catch (error) {
    return 'light'
  }
}

// 模块级单例：三个用户页与 LifeNav 共享同一份主题状态
const theme = ref(readStoredTheme())

export function useLifeTheme() {
  function setTheme(next) {
    const value = next === 'dark' ? 'dark' : 'light'
    theme.value = value
    try {
      window.localStorage.setItem(STORAGE_KEY, value)
    } catch (error) {
      /* 隐私模式下忽略 */
    }
  }

  function toggleTheme() {
    setTheme(theme.value === 'dark' ? 'light' : 'dark')
  }

  return { theme, setTheme, toggleTheme }
}
