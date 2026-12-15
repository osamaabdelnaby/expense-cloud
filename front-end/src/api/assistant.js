import http from './http'

/**
 * Spend Assistant backend client (via the API gateway).
 *
 * The gateway/proxy terminates at service-claim, which either answers through the
 * configured OpenAI-compatible LLM (source: "AI") or through its deterministic
 * LOCAL RULES engine (source: "LOCAL_RULES"). Both always return HTTP 200.
 */

/**
 * Single source of truth for the Spend Assistant endpoint.
 *
 * The `/service-claim` prefix is MANDATORY: the gateway only routes `/service-claim/**`
 * (path route -> lb://service-claim, StripPrefix=1). A path such as `/claim/assistant/chat`
 * (or `/assistant/chat`) that drops the prefix matches no gateway route and returns 404.
 * Every assistant call (status + chat, and any retry) must be built from this constant.
 */
export const ASSISTANT_BASE_PATH = '/service-claim/claim/assistant'

/**
 * Deterministic resolver for a Spend Assistant route — the ONE place that turns
 * any input into the canonical, fully-prefixed gateway path.
 *
 * It is idempotent and anchor-based: it keeps only the meaningful tail *after* the
 * `assistant` segment, then re-prepends the canonical `/service-claim/claim/assistant`
 * base. That makes it impossible to emit a partially-stripped path, no matter what
 * a caller (or a misconfigured env var) supplies:
 *
 *   resolveAssistantPath('chat')                                -> '/service-claim/claim/assistant/chat'
 *   resolveAssistantPath('/assistant/chat')                     -> '/service-claim/claim/assistant/chat'
 *   resolveAssistantPath('/claim/assistant/chat')               -> '/service-claim/claim/assistant/chat'
 *   resolveAssistantPath('/service-claim/claim/assistant/chat') -> '/service-claim/claim/assistant/chat'
 *
 * @param {string} raw a bare action (`chat`) or any partially-stripped/full route.
 */
export function resolveAssistantPath(raw) {
  const tail = String(raw || '').split('/').filter(Boolean)
  const anchor = tail.lastIndexOf('assistant')
  const leaf = anchor >= 0 ? tail.slice(anchor + 1) : tail
  return `${ASSISTANT_BASE_PATH}/${leaf.join('/')}`.replace(/\/+$/, '')
}

/** GET /service-claim/claim/assistant/status -> { mode: "AI"|"LOCAL_RULES", model } */
export function getAssistantStatus() {
  return http.get(resolveAssistantPath('status'))
}

/**
 * POST /service-claim/claim/assistant/chat -> { source, answer, model, notice, card, ... }
 * @param {string} question the user's message
 * @param {object} context  live snapshot: { employee, budget, stats }
 */
export function askAssistant(question, context) {
  return http.post(resolveAssistantPath('chat'), { question, context })
}

/**
 * POST /service-claim/claim/assistant/simulate -> BudgetSimulationView
 *
 * Read-only "what-if" projection of a hypothetical spend against the caller's
 * live budget + policy limits. The server never writes a claim or budget row.
 * @param {{ amount: number, category?: string }} payload
 * @returns {Promise<{ amount, category, currentBudgetTotal, currentUsed, currentRemaining,
 *   projectedUsed, projectedRemaining, projectedBurnPercent, singleClaimLimit,
 *   withinSingleClaimLimit, withinBudget, status, explanation }>}
 */
export function simulateBudget(payload) {
  return http.post(resolveAssistantPath('simulate'), payload)
}

/**
 * GET /service-claim/claim/assistant/history
 * The authenticated user's saved conversation, oldest first.
 * @returns {Promise<Array<{ id, role, content, createdAt }>>}
 */
export function fetchChatHistory() {
  return http.get(resolveAssistantPath('history'))
}

/**
 * DELETE /service-claim/claim/assistant/history
 * Deletes only the authenticated user's saved conversation.
 * @returns {Promise<number>} the number of removed messages
 */
export function clearChatHistory() {
  return http.delete(resolveAssistantPath('history'))
}
