import { createRouter, createWebHistory } from 'vue-router'

/**
 * 路由表
 *
 * 布局说明：除登录页外，所有页面都套在 Layout 里（左侧菜单 + 顶栏），
 * 所以用嵌套路由 children，Layout 作为父级。
 *
 * meta.roles：允许访问该页面的角色列表；缺省表示所有登录用户可访问。
 * 角色取值与后端一致：ADMIN / DOCTOR / EMPLOYEE。
 */
const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue'),
    meta: { title: '登录', noAuth: true }
  },
  {
    path: '/',
    component: () => import('../views/Layout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('../views/Dashboard.vue'),
        meta: { title: '首页看板', icon: 'Odometer' }
      },
      {
        path: 'employee',
        name: 'Employee',
        component: () => import('../views/Employee.vue'),
        // 员工管理属于 HR 管理数据，员工角色不开放（按正常企业角色分配）
        meta: { title: '员工管理', icon: 'User', roles: ['ADMIN', 'DOCTOR'] }
      },
      {
        path: 'package',
        name: 'Package',
        component: () => import('../views/Package.vue'),
        meta: { title: '体检套餐', icon: 'Box' }
      },
      {
        path: 'order',
        name: 'Order',
        component: () => import('../views/Order.vue'),
        meta: { title: '体检预约', icon: 'Calendar' }
      },
      {
        path: 'report',
        name: 'Report',
        component: () => import('../views/Report.vue'),
        meta: { title: '体检报告', icon: 'Document' }
      },
      {
        path: 'report/:id',
        name: 'ReportDetail',
        component: () => import('../views/ReportDetail.vue'),
        meta: { title: '报告详情', hidden: true }
      },
      {
        path: 'ai-recommend',
        name: 'AiRecommend',
        component: () => import('../views/AiRecommend.vue'),
        meta: { title: '智能套餐推荐', icon: 'MagicStick', highlight: true }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/dashboard'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

/** 读当前角色（登录后写入 localStorage，键名 userInfo） */
function currentRole() {
  try {
    return JSON.parse(localStorage.getItem('userInfo') || '{}').role || ''
  } catch (e) {
    return ''
  }
}

/**
 * 全局前置守卫：没 Token 的统统赶回登录页；有 Token 但角色不在页面白名单内的，
 * 跳回首页看板（越权访问的兜底）。
 *
 * 注意：这里判断的是"本地有没有 Token"以及"角色是否匹配"，不是"Token 有没有效"。
 * Token 是否有效由后端拦截器说了算，失效时前端会收到 401 再跳转。
 */
router.beforeEach((to, from, next) => {
  document.title = to.meta.title ? `${to.meta.title} - 智康云` : '智康云'

  const token = localStorage.getItem('token')
  if (to.meta.noAuth) {
    // 已登录还去登录页，直接送进首页
    if (token && to.name === 'Login') {
      return next('/dashboard')
    }
    return next()
  }

  if (!token) {
    return next({ path: '/login', query: { redirect: to.fullPath } })
  }

  // 角色白名单校验：页面声明了 roles 且当前角色不在其中时，拒绝访问
  const role = currentRole()
  if (to.meta.roles && !to.meta.roles.includes(role)) {
    ElMessage.warning('当前角色无权访问该页面')
    return next('/dashboard')
  }

  next()
})

export default router
