/**
 * Front-end claim advisor backing the "AI Check" button and the
 * "Quick Parse Text" tool.
 *
 * External AI is opt-in through the shared helper (see ./aiHelper.js): the
 * endpoint is used only when VITE_AI_ENDPOINT is set, otherwise — and on any
 * failure — a deterministic local rule/mock engine runs, so both tools work
 * with no API key and no backend AI service.
 */

import { askAi, isAiConfigured } from './aiHelper'

export { isAiConfigured }

const CATEGORY_KEYWORDS = {
  TRAVEL: [
    'travel', 'trip', 'flight', 'air', 'plane', 'train', 'rail', 'taxi',
    'uber', 'transport', 'ticket', 'mileage', 'airport', 'station', 'drive'
  ],
  HOTEL: [
    'hotel', 'stay', 'accommodation', 'lodging', 'room', 'inn', 'resort',
    'night', 'check-in', 'checkin'
  ],
  CLIENT_MEAL: [
    'meal', 'lunch', 'dinner', 'breakfast', 'banquet', 'dining', 'restaurant',
    'entertain', 'entertainment', 'hospitality', 'drinks', 'coffee', 'client'
  ],
  EQUIPMENT: [
    'equipment', 'laptop', 'notebook', 'monitor', 'screen', 'keyboard', 'mouse',
    'headset', 'phone', 'device', 'hardware', 'printer', 'chair', 'desk',
    'gadget', 'accessory', 'purchase', 'buy'
  ]
}

const CATEGORY_LABELS = {
  TRAVEL: 'Business travel expense',
  HOTEL: 'Accommodation expense',
  CLIENT_MEAL: 'Client entertainment expense',
  EQUIPMENT: 'Equipment purchase'
}

function money(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '0.00 CNY'
  return `${num.toLocaleString('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })} CNY`
}

function suggestCategory(description, current) {
  const text = ` ${String(description || '').toLowerCase()} `
  let best = current
  let bestScore = 0
  for (const [category, words] of Object.entries(CATEGORY_KEYWORDS)) {
    const score = words.reduce((n, word) => n + (text.includes(word) ? 1 : 0), 0)
    if (score > bestScore) {
      best = category
      bestScore = score
    }
  }
  return best
}

function assessRisk(amount, context) {
  const amt = Number(amount) || 0
  const limit = Number(context.singleLimit) || 0
  const rawRemaining = context.remainingBudget

  if (limit > 0 && amt > limit) {
    return {
      level: 'high',
      note: `Amount ${money(amt)} exceeds the single-claim limit of ${money(
        limit
      )} — this claim will be routed to PENDING for manager approval.`
    }
  }

  if (rawRemaining !== undefined && rawRemaining !== null) {
    const remaining = Number(rawRemaining)
    if (!Number.isNaN(remaining)) {
      if (remaining <= 0) {
        return {
          level: 'high',
          note: `The department has no remaining budget — a budget deduct would be rejected.`
        }
      }
      const ratio = amt / remaining
      const percent = Math.round(ratio * 100)
      if (ratio >= 0.5) {
        return {
          level: 'high',
          note: `This claim consumes ${percent}% of the remaining department budget (${money(
            remaining
          )} left) — flag for extra scrutiny before approval.`
        }
      }
      if (ratio >= 0.2) {
        return {
          level: 'medium',
          note: `This claim consumes ${percent}% of the remaining department budget (${money(
            remaining
          )} left) — within policy but worth noting.`
        }
      }
      return {
        level: 'low',
        note: `Within the single-claim limit; the department budget looks healthy (${money(
          remaining
        )} remaining).`
      }
    }
  }

  if (limit > 0) {
    return {
      level: 'low',
      note: `Within the single-claim limit of ${money(limit)}.`
    }
  }
  return { level: 'low', note: 'No single-claim limit on file for this employee.' }
}

function tidy(text) {
  let value = String(text || '').replace(/\s+/g, ' ').trim()
  if (!value) return 'Please provide a short business justification.'
  value = value.charAt(0).toUpperCase() + value.slice(1)
  if (!/[.!?]$/.test(value)) value += '.'
  return value
}

function polishDescription({ category, amount, description }, context) {
  const label = CATEGORY_LABELS[category] || category
  const dept = context.departmentName ? ` for the ${context.departmentName}` : ''
  return `${label} of ${money(amount)}${dept} — ${tidy(description)}`
}

/** Deterministic, offline rule/mock engine — always available. */
export function analyzeLocally(input, context = {}) {
  const category = input.category || 'TRAVEL'
  const suggestedCategory = suggestCategory(input.description, category)
  const risk = assessRisk(input.amount, context)
  return {
    source: 'rules',
    suggestedCategory,
    riskLevel: risk.level,
    riskNote: risk.note,
    suggestedDescription: polishDescription({ ...input, category: suggestedCategory }, context)
  }
}

function normalizeRemote(data, input, context) {
  const local = analyzeLocally(input, context)
  return {
    source: 'ai',
    suggestedCategory: data.suggestedCategory || local.suggestedCategory,
    riskLevel: data.riskLevel || local.riskLevel,
    riskNote: data.riskNote || local.riskNote,
    suggestedDescription: data.suggestedDescription || local.suggestedDescription
  }
}

/**
 * Run the claim analysis. Uses the external endpoint when configured, and
 * transparently degrades to local rules when it is missing or unreachable.
 */
export async function aiCheck(input, context = {}) {
  const local = analyzeLocally(input, context)
  return askAi({ ...input, context }, local, (data) => normalizeRemote(data, input, context))
}

/* ------------------------------------------------------------------ *
 * Quick Parse Text — turn raw receipt notes into draft claim fields.
 * ------------------------------------------------------------------ */

// Matches an optional currency marker before/after a numeric amount.
const AMOUNT_PATTERN =
  /(?:(cny|rmb|yuan|usd|eur|¥|\$|€)\s*)?(\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)(?:\s*(cny|rmb|yuan|usd|eur|元))?/gi

/** Pull the most likely expense amount out of free-form text. */
export function extractAmount(text) {
  const source = String(text || '')
  const matches = []
  let match
  AMOUNT_PATTERN.lastIndex = 0
  while ((match = AMOUNT_PATTERN.exec(source)) !== null) {
    const value = Number(match[2].replace(/,/g, ''))
    const before = source[match.index - 1]
    const after = source[match.index + match[0].length]
    // skip numbers embedded in dates/times (e.g. 2026-12-05, 10:30)
    if ('-/:%'.includes(before) || '-/:'.includes(after)) continue
    if (Number.isNaN(value) || value <= 0 || value > 1_000_000) continue
    matches.push({ value, marked: Boolean(match[1] || match[3]) })
  }
  if (!matches.length) return 0
  const marked = matches.find((m) => m.marked)
  if (marked) return marked.value
  return matches.reduce((max, m) => (m.value > max ? m.value : max), 0)
}

/** Strip amount tokens so the remaining text can serve as the description. */
function cleanNote(text) {
  return String(text || '')
    .replace(AMOUNT_PATTERN, ' ')
    .replace(/[¥$€]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
}

function describeFromNote(note, category, amount) {
  const cleaned = cleanNote(note)
  if (!cleaned) {
    return polishDescription({ category, amount, description: note }, {})
  }
  const sentence = tidy(cleaned)
  const label = CATEGORY_LABELS[category] || category
  return amount > 0 ? `${label} of ${money(amount)} — ${sentence}` : sentence
}

/** Deterministic, offline parser — always available. */
export function parseLocally(text, context = {}) {
  const note = String(text || '').trim()
  const category = suggestCategory(note, context.defaultCategory || 'TRAVEL')
  const amount = extractAmount(note)
  return {
    source: 'rules',
    category,
    amount,
    description: describeFromNote(note, category, amount)
  }
}

function normalizeParsed(data, local) {
  const amount = Number(data.amount)
  return {
    source: 'ai',
    category: data.category || local.category,
    amount: Number.isFinite(amount) && amount > 0 ? amount : local.amount,
    description: data.description || local.description
  }
}

/**
 * Parse raw expense text / receipt notes into draft claim fields. Uses the
 * external endpoint when configured, and degrades to local parsing otherwise.
 */
export async function quickParse(text, context = {}) {
  const local = parseLocally(text, context)
  return askAi({ task: 'quick-parse', text, context }, local, normalizeParsed)
}
