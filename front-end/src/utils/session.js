/**
 * Session helpers: JWT + employee (with department) metadata persisted in localStorage.
 */
const TOKEN_KEY = 'expense_cloud_token'
const EMPLOYEE_KEY = 'expense_cloud_employee'

export function saveSession(token, employee) {
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(EMPLOYEE_KEY, JSON.stringify(employee))
}

export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

export function getEmployee() {
  const raw = localStorage.getItem(EMPLOYEE_KEY)
  return raw ? JSON.parse(raw) : null
}

export function isAuthenticated() {
  return !!getToken()
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(EMPLOYEE_KEY)
}
