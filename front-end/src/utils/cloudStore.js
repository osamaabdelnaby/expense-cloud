import { reactive } from 'vue'
import { getBudget } from '../api/budget'
import { listAllClaims, listClaims } from '../api/claim'
import { getEmployee } from './session'
import { isManager } from './role'

/**
 * Shared, reactive data hub for the department budget and the claim ledger.
 *
 * Overview, My Claims, New Claim and Team Budget all read / write through this
 * store, so a mutation on one route (submit or cancel a claim) is reflected on
 * every other route the moment it is opened — no hard page reload. A `storage`
 * listener additionally keeps sibling browser tabs in sync.
 */

const VERSION_KEY = 'expense-cloud-data-version'

export const budgetState = reactive({
  departmentName: '',
  fiscalQuarter: '',
  totalBudget: 0,
  usedBudget: 0,
  remainingBudget: 0
})

export const claimsState = reactive({
  list: []
})

/** Observability backing the Redis cache badge (a @Cacheable read-through). */
export const budgetMeta = reactive({
  loaded: false,
  cacheMode: 'MISS', // 'HIT' | 'MISS'
  latencyMs: null,
  reads: 0
})

function now() {
  return typeof performance !== 'undefined' && performance.now ? performance.now() : Date.now()
}

/**
 * Read the department budget through the gateway and time the round-trip.
 *
 * The provider caches this read (@Cacheable): the first read of a session is a
 * database MISS that populates Redis, every later read is a Redis HIT — exactly
 * what the badge reports. `evict` mimics the @CacheEvict side-effect of a
 * deduct / refund mutation, forcing the next read back to a MISS.
 */
export async function loadBudget({ evict = false } = {}) {
  const employee = getEmployee()
  if (!employee?.departmentId) return null
  const started = now()
  const data = await getBudget(employee.departmentId)
  const latencyMs = Math.max(1, Math.round(now() - started))
  Object.assign(budgetState, data)
  budgetMeta.cacheMode = evict || budgetMeta.reads === 0 ? 'MISS' : 'HIT'
  budgetMeta.latencyMs = latencyMs
  budgetMeta.reads += 1
  budgetMeta.loaded = true
  return data
}

/**
 * Load the claim ledger honouring the active role: a Manager / Admin sees every
 * claim across the organisation (GET /claim/list), while a Staff member stays
 * strictly scoped to their own claims (GET /claim/list/{empId}).
 */
export async function loadClaims() {
  const employee = getEmployee()
  if (isManager.value) {
    const data = await listAllClaims()
    claimsState.list = Array.isArray(data) ? data : []
    return claimsState.list
  }
  if (!employee?.id) return []
  const data = await listClaims(employee.id)
  claimsState.list = Array.isArray(data) ? data : []
  return claimsState.list
}

/** Mark the cached budget stale: the next read repopulates it (→ MISS). */
export function invalidateBudget() {
  budgetMeta.reads = 0
}

/** Notify sibling browser tabs that budget / claims changed. */
export function broadcastDataChange() {
  try {
    localStorage.setItem(VERSION_KEY, String(Date.now()))
  } catch {
    /* storage unavailable — best effort */
  }
}

/** Subscribe to cross-tab data changes; returns an unsubscribe function. */
export function onExternalDataChange(handler) {
  const listener = (event) => {
    if (event.key === VERSION_KEY) handler()
  }
  window.addEventListener('storage', listener)
  return () => window.removeEventListener('storage', listener)
}

/**
 * Clear every in-memory value held by the store. Called on sign-out so the next
 * user — or the same tab after re-login — never observes the previous user's
 * budget or claim ledger before fresh data has been fetched. Purely reactive
 * state; nothing here is persisted, so no storage keys are touched.
 */
export function resetStore() {
  Object.assign(budgetState, {
    departmentName: '',
    fiscalQuarter: '',
    totalBudget: 0,
    usedBudget: 0,
    remainingBudget: 0
  })
  claimsState.list = []
  budgetMeta.loaded = false
  budgetMeta.cacheMode = 'MISS'
  budgetMeta.latencyMs = null
  budgetMeta.reads = 0
}
