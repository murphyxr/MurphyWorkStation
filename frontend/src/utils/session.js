/**
 * 登录态存储（FR-LGN-005 / NFR-SEC-004）
 *
 * - 勾选「记住登录状态」→ localStorage（关闭浏览器仍有效）
 * - 未勾选 → sessionStorage（关闭标签页即失效）
 *
 * 读取时先 sessionStorage 再 localStorage，因此 router 守卫、axios 拦截器、
 * Layout 退出登录都通过本模块访问，避免出现「登录成功但下次请求 401」。
 * 密码永远不写入任何存储（NFR-SEC-001）。
 */

const TOKEN_KEY = 'token'
const USER_KEY = 'user'

/** 返回可用的存储介质及其「是否持久」标记；隐私模式下访问可能抛错，需跳过。 */
function availableStores() {
  const list = []
  try {
    list.push({ store: window.sessionStorage, persistent: false })
  } catch (error) {
    /* 隐私模式下 sessionStorage 可能不可用 */
  }
  try {
    list.push({ store: window.localStorage, persistent: true })
  } catch (error) {
    /* 隐私模式下 localStorage 可能不可用 */
  }
  return list
}

export function saveSession(payload, remember) {
  const token = payload && payload.token
  const user = payload && payload.user
  clearSession()
  const stores = availableStores()
  const target = stores.find((item) => item.persistent === !!remember) || stores[0]
  if (!target) return
  target.store.setItem(TOKEN_KEY, token)
  target.store.setItem(USER_KEY, user ? JSON.stringify(user) : '')
}

export function getToken() {
  const stores = availableStores()
  for (let i = 0; i < stores.length; i += 1) {
    const token = stores[i].store.getItem(TOKEN_KEY)
    if (token) return token
  }
  return null
}

export function getUser() {
  const stores = availableStores()
  for (let i = 0; i < stores.length; i += 1) {
    const raw = stores[i].store.getItem(USER_KEY)
    if (raw) {
      try {
        return JSON.parse(raw)
      } catch (error) {
        return null
      }
    }
  }
  return null
}

export function clearSession() {
  availableStores().forEach((item) => {
    item.store.removeItem(TOKEN_KEY)
    item.store.removeItem(USER_KEY)
  })
}

export function hasSession() {
  return !!getToken()
}

/** 当前登录用户是否为管理员（FR-AUTH-001 / FR-AUTH-004：角色来自登录响应） */
export function isAdmin() {
  const user = getUser()
  return !!user && user.role === 'ADMIN'
}

export default { saveSession, getToken, getUser, clearSession, hasSession, isAdmin }
