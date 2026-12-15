import http from './http'

/** GET /service-budget/budget/dept/{deptId} -> BudgetDTO */
export function getBudget(deptId) {
  return http.get(`/service-budget/budget/dept/${deptId}`)
}
