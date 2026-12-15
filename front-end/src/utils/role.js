import { computed, reactive } from 'vue'
import { getEmployee } from './session'

/**
 * Role resolution for the login-driven Staff / Manager UI separation.
 *
 * The signed-in employee's `role` (from the login response, cached in
 * localStorage) is the single source of truth. Values are normalised
 * case-insensitively so `STAFF`, `Staff`, `MANAGER`, `Manager`, `ADMIN` and
 * `ROLE_ADMIN` all resolve predictably.
 *
 * A presentation-only "demo role" override lets the presenter preview the other
 * workspace without changing the real account. It never touches the session /
 * token, and it is cleared on sign-out and on every fresh login.
 */

const DEMO_KEY = 'expense-cloud-demo-role'

/** Collapse any backend role value to the two supported UI roles. */
export function normalizeRole(value) {
  const token = String(value ?? '').trim().toUpperCase()
  if (!token) return 'STAFF'
  return token.includes('MANAGER') || token.includes('ADMIN') ? 'MANAGER' : 'STAFF'
}

export function isManagerRole(value) {
  return normalizeRole(value) === 'MANAGER'
}

function readDemoRole() {
  try {
    const raw = localStorage.getItem(DEMO_KEY)
    return raw === 'MANAGER' || raw === 'STAFF' ? raw : ''
  } catch {
    return ''
  }
}

export const roleState = reactive({
  employeeRole: normalizeRole(getEmployee()?.role),
  demoRole: readDemoRole()
})

/** Role actually driving the UI: the demo override when set, else the login role. */
export const activeRole = computed(() => roleState.demoRole || roleState.employeeRole)
export const isManager = computed(() => activeRole.value === 'MANAGER')

/** Re-read the signed-in employee's role. Call after login and on each navigation. */
export function refreshRole() {
  roleState.employeeRole = normalizeRole(getEmployee()?.role)
}

/** Presentation helper: pin the UI to a role; pass '' to follow the login role. */
export function setDemoRole(role) {
  const next = role === 'MANAGER' || role === 'STAFF' ? role : ''
  roleState.demoRole = next
  try {
    if (next) localStorage.setItem(DEMO_KEY, next)
    else localStorage.removeItem(DEMO_KEY)
  } catch {
    /* storage unavailable — keep the in-memory override */
  }
}

export function clearDemoRole() {
  setDemoRole('')
}
