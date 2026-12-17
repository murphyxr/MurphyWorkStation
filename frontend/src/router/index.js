import { createRouter, createWebHistory } from 'vue-router'
import { getToken, isAdmin } from '../utils/session'

/**
 * 路由表（MWS-SPEC-002 FR-NAV-005 / §4.1）
 *  - /login                 登录（未登录）
 *  - /                      工作台（所有已登录用户）
 *  - /settings/users        用户管理（ADMIN）
 *  - /settings/invite-codes 邀请码管理（ADMIN）
 *  - /settings/llm-api      大模型 API（ADMIN，MWS-SPEC-003）
 *  - /life                  写下岔路（已登录，MWS-SPEC-003）
 *  - /life/result/:id       三条路线（已登录）
 *  - /life/detail/:id/:routeKey 路线详情（已登录）
 *  - /users                 旧路径：ADMIN → /settings/users，其他 → /
 */
const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/',
    component: () => import('../views/Layout.vue'),
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('../views/WorkbenchView.vue'),
        meta: { title: '工作台' }
      },
      {
        path: 'settings',
        component: () => import('../views/SettingsLayout.vue'),
        meta: { admin: true },
        redirect: '/settings/users',
        children: [
          {
            path: 'users',
            name: 'settings-users',
            component: () => import('../views/Users.vue'),
            meta: { admin: true, title: '用户管理' }
          },
          {
            path: 'invite-codes',
            name: 'settings-invite-codes',
            component: () => import('../views/InviteCodes.vue'),
            meta: { admin: true, title: '邀请码管理' }
          },
          {
            path: 'llm-api',
            name: 'settings-llm-api',
            component: () => import('../views/LlmApi.vue'),
            meta: { admin: true, title: '大模型 API' }
          }
        ]
      }
    ]
  },
  {
    // MWS-SPEC-003：用户侧三页，独立 Apple 风格页面（不套深空 Layout），仅需登录
    path: '/life',
    name: 'life-input',
    component: () => import('../views/life/LifeInputView.vue'),
    meta: { title: '写下岔路' }
  },
  {
    path: '/life/result/:id',
    name: 'life-result',
    component: () => import('../views/life/LifeResultView.vue'),
    meta: { title: '三条路线' }
  },
  {
    path: '/life/detail/:id/:routeKey',
    name: 'life-detail',
    component: () => import('../views/life/LifeDetailView.vue'),
    meta: { title: '路线详情' }
  },
  {
    // FR-NAV-005：旧 /users 兼容
    path: '/users',
    redirect: () => (isAdmin() ? '/settings/users' : '/')
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  // FR-LGN-005：token 可能存放在 localStorage（记住登录）或 sessionStorage
  const token = getToken()

  if (to.meta.public) {
    // FR-HOME-001：已登录访问 /login → 工作台
    if (to.path === '/login' && token) return { path: '/' }
    return true
  }

  // FR-AUTH-002：未登录访问受保护路由 → /login
  if (!token) return { path: '/login' }

  // FR-AUTH-002：非 ADMIN 访问设置页 → 静默回到工作台（不弹错误提示）
  const requiresAdmin = to.matched.some((record) => record.meta && record.meta.admin)
  if (requiresAdmin && !isAdmin()) return { path: '/' }

  return true
})

router.afterEach((to) => {
  const title = to.meta && to.meta.title
  document.title = title ? title + ' · Murphy 的个人工作站' : 'Murphy 的个人工作站'
})

export default router
