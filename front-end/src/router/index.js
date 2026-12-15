import { createRouter, createWebHistory } from 'vue-router'
import { isAuthenticated } from '../utils/session'
import { isManager, refreshRole } from '../utils/role'

const routes = [
  { path: '/', redirect: '/dashboard' },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true }
  },
  {
    path: '/dashboard',
    name: 'dashboard',
    component: () => import('../views/DashboardView.vue'),
    meta: { nav: 'overview' }
  },
  {
    path: '/claims',
    name: 'claims',
    component: () => import('../views/ClaimCenterView.vue'),
    meta: { nav: 'myClaims' }
  },
  {
    path: '/claims/new',
    name: 'newClaim',
    component: () => import('../views/NewClaimView.vue'),
    meta: { nav: 'newClaim' }
  },
  {
    path: '/my-spending',
    name: 'mySpending',
    component: () => import('../views/MySpendingView.vue'),
    meta: { nav: 'mySpending' }
  },
  {
    path: '/help',
    name: 'help',
    component: () => import('../views/HelpGuideView.vue'),
    meta: { nav: 'help' }
  },
  {
    path: '/budget',
    name: 'teamBudget',
    component: () => import('../views/BudgetView.vue'),
    meta: { nav: 'teamBudget', managerOnly: true }
  },
  {
    path: '/settings',
    name: 'settings',
    component: () => import('../views/SettingsView.vue'),
    meta: { nav: 'settings' }
  },
  {
    path: '/intelligence',
    name: 'intelligence',
    component: () => import('../views/SpendIntelligenceView.vue'),
    meta: { nav: 'intelligence', managerOnly: true }
  },
  {
    path: '/workflows',
    name: 'workflows',
    component: () => import('../views/ApprovalWorkflowsView.vue'),
    meta: { nav: 'workflows', managerOnly: true }
  },
  {
    path: '/budget-forecasting',
    name: 'budgetForecasting',
    component: () => import('../views/BudgetForecastingView.vue'),
    meta: { nav: 'forecasting', managerOnly: true }
  },
  {
    path: '/compliance-audit',
    name: 'complianceAudit',
    component: () => import('../views/ComplianceAuditView.vue'),
    meta: { nav: 'compliance', managerOnly: true }
  },
  {
    path: '/settlements',
    name: 'settlements',
    component: () => import('../views/SettlementsView.vue'),
    meta: { nav: 'settlements', managerOnly: true }
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// Protect every non-public route behind a valid session, and keep the resolved
// role in sync with the persisted session on every navigation.
router.beforeEach((to) => {
  refreshRole()

  if (!to.meta.public && !isAuthenticated()) {
    return { path: '/login' }
  }
  if (to.path === '/login' && isAuthenticated()) {
    return { path: '/dashboard' }
  }
  // Staff (or anyone without a manager role) hitting a manager-only workspace is
  // routed back to their own dashboard instead of exposing restricted screens.
  if (to.meta.managerOnly && !isManager.value) {
    return { path: '/dashboard' }
  }
  return true
})

export default router
