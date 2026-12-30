import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import type { Role } from '@/api/types'
import { homeFor } from '@/config/navigation'
import { useSessionStore } from '@/stores/session'

declare module 'vue-router' {
  interface RouteMeta {
    /** Reachable without a session (sign-in page). */
    public?: boolean
    /** Roles allowed; absent = any signed-in user. The backend enforces the same rule. */
    roles?: Role[]
    title?: string
  }
}

const PLANNING: Role[] = ['ADMIN', 'REGIONAL_PLANNER']
const STOCK: Role[] = ['ADMIN', 'REGIONAL_PLANNER', 'PHARMACIST', 'QUALITY']
const QUALITY: Role[] = ['ADMIN', 'QUALITY']

const routes: RouteRecordRaw[] = [
  { path: '/signin', component: () => import('@/views/LoginView.vue'), meta: { public: true, title: 'Sign in' } },
  { path: '/', redirect: () => '/home' },
  { path: '/home', component: { render: () => null }, meta: { title: 'Home' } },

  { path: '/dashboard', component: () => import('@/views/DashboardView.vue'), meta: { roles: PLANNING, title: 'Dashboard' } },

  { path: '/stock', component: () => import('@/views/stock/SiteStockView.vue'), meta: { roles: STOCK, title: 'Site stock' } },
  {
    path: '/stock/:stockId/movements',
    component: () => import('@/views/stock/StockMovementsView.vue'),
    props: (route) => ({ stockId: Number(route.params.stockId) }),
    meta: { roles: STOCK, title: 'Stock movements' },
  },
  {
    path: '/deliveries',
    component: () => import('@/views/deliveries/IncomingDeliveriesView.vue'),
    meta: { roles: ['ADMIN', 'REGIONAL_PLANNER', 'PHARMACIST'], title: 'Incoming deliveries' },
  },

  { path: '/orders', component: () => import('@/views/orders/OrdersView.vue'), meta: { title: 'Orders' } },
  { path: '/orders/new', component: () => import('@/views/orders/OrderCreateView.vue'), meta: { roles: PLANNING, title: 'New order' } },
  {
    path: '/orders/:id',
    component: () => import('@/views/orders/OrderDetailView.vue'),
    props: (route) => ({ id: Number(route.params.id) }),
    meta: { title: 'Order' },
  },
  {
    path: '/orders/:id/plan',
    component: () => import('@/views/shipments/ShipmentPlanView.vue'),
    props: (route) => ({ orderId: Number(route.params.id) }),
    meta: { roles: PLANNING, title: 'Plan shipment' },
  },

  {
    path: '/shipments',
    component: () => import('@/views/shipments/ShipmentsView.vue'),
    meta: { roles: ['ADMIN', 'REGIONAL_PLANNER', 'SUPPLIER', 'PARTNER'], title: 'Shipments' },
  },
  {
    path: '/shipments/:id',
    component: () => import('@/views/shipments/ShipmentDetailView.vue'),
    props: (route) => ({ id: Number(route.params.id) }),
    meta: { title: 'Shipment' },
  },

  {
    path: '/traceability',
    component: () => import('@/views/quality/TraceabilityView.vue'),
    meta: { roles: ['ADMIN', 'QUALITY', 'REGIONAL_PLANNER'], title: 'Batch traceability' },
  },
  { path: '/quality', component: () => import('@/views/quality/QualityView.vue'), meta: { roles: QUALITY, title: 'Quality issues' } },
  { path: '/recalls', component: () => import('@/views/quality/RecallsView.vue'), meta: { roles: QUALITY, title: 'Recalls' } },
  { path: '/recalls/new', component: () => import('@/views/quality/RecallCreateView.vue'), meta: { roles: ['QUALITY'], title: 'New recall' } },
  {
    path: '/recalls/:id',
    component: () => import('@/views/quality/RecallDetailView.vue'),
    props: (route) => ({ id: Number(route.params.id) }),
    meta: { roles: QUALITY, title: 'Recall' },
  },

  { path: '/alerts', component: () => import('@/views/alerts/AlertsView.vue'), meta: { title: 'Alerts' } },

  { path: '/admin/users', component: () => import('@/views/admin/UsersView.vue'), meta: { roles: ['ADMIN'], title: 'Users' } },
  {
    path: '/admin/reference',
    component: () => import('@/views/admin/ReferenceDataView.vue'),
    meta: { roles: ['ADMIN'], title: 'Reference data' },
  },
  { path: '/admin/audit', component: () => import('@/views/admin/AuditView.vue'), meta: { roles: ['ADMIN'], title: 'Audit trail' } },
  { path: '/reports', component: () => import('@/views/reports/ReportsView.vue'), meta: { roles: QUALITY, title: 'Compliance reports' } },

  { path: '/forbidden', component: () => import('@/views/errors/ForbiddenView.vue'), meta: { title: 'Access denied' } },
  { path: '/:pathMatch(.*)*', component: () => import('@/views/errors/NotFoundView.vue'), meta: { title: 'Not found' } },
]

export const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  const session = useSessionStore()
  if (!session.ready) await session.restore()

  if (to.meta.public) {
    return session.me ? homeFor(session.me.role) : true
  }
  if (!session.me) {
    return { path: '/signin', query: to.fullPath !== '/home' ? { redirect: to.fullPath } : {} }
  }
  if (to.path === '/home') return homeFor(session.me.role)
  if (to.meta.roles && !to.meta.roles.includes(session.me.role)) return '/forbidden'
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · Supply Chain Command Center` : 'Supply Chain Command Center'
})
