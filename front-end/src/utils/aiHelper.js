/**
 * Shared AI request / fallback helper.
 *
 * Centralises the opt-in external-AI contract used by the claim advisor, the
 * dashboard spend assistant and the claim "Quick Parse Text" tool:
 *   - an external endpoint is used ONLY when VITE_AI_ENDPOINT is configured;
 *   - VITE_AI_API_KEY (optional) is forwarded as a bearer token;
 *   - any missing config or request failure transparently degrades to the
 *     caller's deterministic local rule engine, so every feature keeps working
 *     with no API key and no backend AI service.
 *
 * Optional config (.env / .env.local in front-end/):
 *   VITE_AI_ENDPOINT   backend or relay URL accepting a JSON payload
 *   VITE_AI_API_KEY    bearer token forwarded to that endpoint
 *   VITE_AI_TIMEOUT_MS request timeout before falling back (default 8000)
 *
 * Endpoint safety: this helper uses a raw fetch(), which — unlike the shared
 * Axios client (src/api/http.js) — does NOT resolve relative paths against the
 * gateway. `resolveAiEndpoint()` therefore normalises the configured URL so it
 * always reaches the API gateway (port 7000) WITH its `/service-claim` prefix.
 */

import { GATEWAY_BASE_URL } from '../api/http'
import { resolveAssistantPath } from '../api/assistant'

export function isAiConfigured() {
  return Boolean(import.meta.env.VITE_AI_ENDPOINT)
}

/**
 * Normalise a configured AI endpoint onto the gateway so the `/service-claim/claim`
 * prefixes are never dropped.
 *
 * A value such as `http://localhost:7000/claim/assistant/chat` (service prefix
 * omitted), `http://localhost:7000/assistant/chat` (both prefixes omitted) or a
 * bare relative `"/assistant/chat"` all bypass the Axios `baseURL` and reach the
 * gateway as an unroutable path — the gateway then answers 404 and the caller
 * silently falls back to local rules. This resolver:
 *   - resolves relative endpoints against the gateway origin, and
 *   - re-anchors ANY assistant route onto the canonical `/service-claim/claim/assistant/<action>`
 *     via `resolveAssistantPath()` (idempotent — a fully-prefixed path is unchanged),
 * while leaving genuinely external (non-gateway) endpoints and non-assistant
 * gateway routes untouched.
 */
export function resolveAiEndpoint(raw) {
  if (!raw) return raw
  let url
  try {
    url = new URL(raw, GATEWAY_BASE_URL)
  } catch {
    return raw
  }
  // External relays (e.g. OpenAI) are used verbatim.
  if (url.origin !== GATEWAY_BASE_URL) return url.toString()
  // Only assistant routes are re-anchored; other gateway routes are left as-is.
  if (!url.pathname.split('/').includes('assistant')) return url.toString()
  url.pathname = resolveAssistantPath(url.pathname)
  return url.toString()
}

/** Milliseconds before an in-flight AI request is aborted and we fall back. */
const AI_TIMEOUT_MS = Number(import.meta.env.VITE_AI_TIMEOUT_MS) || 8000

function buildHeaders() {
  const headers = { 'Content-Type': 'application/json' }
  if (import.meta.env.VITE_AI_API_KEY) {
    headers.Authorization = `Bearer ${import.meta.env.VITE_AI_API_KEY}`
  }
  return headers
}

/**
 * POST a JSON payload to the configured AI endpoint.
 * Throws when no endpoint is configured, the request times out, or the response
 * is not OK — the caller (`askAi`) then falls back to the local rule engine.
 */
export async function requestAi(payload) {
  if (!isAiConfigured()) {
    throw new Error('No AI endpoint configured')
  }
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), AI_TIMEOUT_MS)
  try {
    const response = await fetch(resolveAiEndpoint(import.meta.env.VITE_AI_ENDPOINT), {
      method: 'POST',
      headers: buildHeaders(),
      body: JSON.stringify(payload),
      signal: controller.signal
    })
    if (!response.ok) {
      throw new Error(`AI endpoint responded ${response.status}`)
    }
    return await response.json()
  } catch (error) {
    if (error.name === 'AbortError') {
      throw new Error(`AI endpoint timed out after ${AI_TIMEOUT_MS}ms`)
    }
    throw error
  } finally {
    clearTimeout(timer)
  }
}

/**
 * Resolve an AI-backed answer with a deterministic local fallback.
 *
 * @param {object}   payload   JSON body sent to the endpoint.
 * @param {object}   local     result produced by the local rule engine.
 * @param {Function} normalize maps the remote JSON to the result shape; return
 *                             a falsy value to keep the local result.
 * @returns {Promise<object>}  the remote result, or the local fallback (with an
 *                             explanatory notice when the endpoint failed).
 */
export async function askAi(payload, local, normalize) {
  if (!isAiConfigured()) {
    return local
  }
  try {
    const data = await requestAi(payload)
    const remote = normalize ? normalize(data, local) : null
    return remote || local
  } catch (error) {
    return {
      ...local,
      notice: `AI endpoint unavailable (${error.message}); used local rules instead.`
    }
  }
}
