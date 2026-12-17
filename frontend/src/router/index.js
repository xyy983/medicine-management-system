import { createRouter, createWebHistory } from 'vue-router'

export const ROLE_HOME_MAP = {
  ADMIN: '/dashboard',
  PHARMACIST: '/stock',
  CASHIER: '/outbound'
}

export function getCurrentUser() {
  try {
    return JSON.parse(localStorage.getItem('med_user') || '{}')
  } catch {
    return {}
  }
}

export function getHomePathByRole(role) {
  return ROLE_HOME_MAP[role] || '/login'
}

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue')
  },
  {
    path: '/',
    component: () => import('../layout/MainLayout.vue'),
    redirect: () => getHomePathByRole(getCurrentUser().role),
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('../views/Dashboard.vue'),
        meta: { title: '工作台概览', roles: ['ADMIN'] }
      },
      {
        path: 'stock',
        name: 'Stock',
        component: () => import('../views/Stock.vue'),
        meta: { title: '库存批次与预警', roles: ['ADMIN', 'PHARMACIST'] }
      },
      {
        path: 'inbound',
        name: 'Inbound',
        component: () => import('../views/Inbound.vue'),
        meta: { title: '采购入库管理', roles: ['PHARMACIST'] }
      },
      {
        path: 'medicines',
        name: 'Medicines',
        component: () => import('../views/Medicines.vue'),
        meta: { title: '药品档案管理', roles: ['PHARMACIST'] }
      },
      {
        path: 'suppliers',
        name: 'Suppliers',
        component: () => import('../views/Suppliers.vue'),
        meta: { title: '供应商管理', roles: ['PHARMACIST'] }
      },
      {
        path: 'outbound',
        name: 'Outbound',
        component: () => import('../views/Outbound.vue'),
        meta: { title: '销售出库收银', roles: ['CASHIER'] }
      },
      {
        path: 'users',
        name: 'Users',
        component: () => import('../views/Users.vue'),
        meta: { title: '员工账号管理', roles: ['ADMIN'] }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: () => getHomePathByRole(getCurrentUser().role)
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('med_token')
  const role = getCurrentUser().role

  if (to.path !== '/login' && !token) {
    next('/login')
    return
  }

  if (to.path === '/login' && token && ROLE_HOME_MAP[role]) {
    next(getHomePathByRole(role))
    return
  }

  const allowedRoles = to.meta?.roles
  if (allowedRoles && (!role || !allowedRoles.includes(role))) {
    next(getHomePathByRole(role))
    return
  }

  next()
})

export default router
