/**
 * "Spend Assistant" answer engine.
 *
 * Primary path: the question is sent to the service-claim assistant endpoint
 * (via the gateway), which answers either through the configured
 * OpenAI-compatible LLM (`source: "AI"`) or through its deterministic
 * intent-gated LOCAL RULES engine (`source: "LOCAL_RULES"`).
 *
 * Offline guard: if that endpoint cannot be reached at all, the same local rule
 * engine bundled here produces the answer, so the widget always responds — no
 * API key and no backend required.
 */
import { askAssistant } from '../api/assistant'

export const quickPrompts = [
  'How much budget is left?',
  'How much have I spent?',
  'How many claims are pending review?',
  'What is my single-claim limit?',
  'What if I spend 1000 on travel?'
]

function num(value) {
  const n = Number(value)
  return Number.isNaN(n) ? 0 : n
}

function money(value) {
  return `${num(value).toLocaleString('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })} CNY`
}

const has = (text, words) => words.some((word) => text.includes(word))

/**
 * Normalise the live view state (employee + BudgetDTO + ClaimVO[]) into a compact
 * snapshot, pre-computing the aggregates the assistant answers from.
 */
export function buildSpendContext({ employee, budget, claims }) {
  const list = Array.isArray(claims) ? claims : []
  const byStatus = list.reduce((acc, claim) => {
    const status = claim.status || 'UNKNOWN'
    acc[status] = (acc[status] || 0) + 1
    return acc
  }, {})
  const amountTotal = list.reduce((sum, claim) => sum + num(claim.amount), 0)
  const largest = list.reduce(
    (max, claim) => (num(claim.amount) > num(max?.amount ?? -1) ? claim : max),
    null
  )

  const total = num(budget?.totalBudget)
  const used = num(budget?.usedBudget)
  const remaining = num(budget?.remainingBudget)

  return {
    employee: employee || null,
    budget: budget
      ? {
          departmentName: budget.departmentName,
          fiscalQuarter: budget.fiscalQuarter,
          totalBudget: total,
          usedBudget: used,
          remainingBudget: remaining
        }
      : null,
    stats: {
      claimCount: list.length,
      pending: (byStatus.PENDING || 0) + (byStatus.PENDING_REVIEW || 0),
      approved: byStatus.APPROVED || 0,
      rejected: byStatus.REJECTED || 0,
      cancelled: byStatus.CANCELLED || 0,
      amountTotal,
      largest: largest
        ? { claimNo: largest.claimNo, amount: num(largest.amount), category: largest.category }
        : null,
      usedPercent: total > 0 ? Math.round((used / total) * 100) : 0
    }
  }
}

function overview(ctx) {
  const { employee, budget, stats } = ctx
  if (!budget) {
    return `${employee.empName} · ${employee.departmentName}: I could not read the department budget yet. ${
      stats.claimCount
    } claim${stats.claimCount === 1 ? '' : 's'} on record.`
  }
  return (
    `${employee.empName} · ${budget.departmentName} (${budget.fiscalQuarter}): ` +
    `${money(budget.remainingBudget)} remaining of ${money(budget.totalBudget)} ` +
    `(${stats.usedPercent}% used). Single-claim limit ${money(employee.singleLimit)}. ` +
    `${stats.claimCount} claim${stats.claimCount === 1 ? '' : 's'} on record.`
  )
}

/** Expense prompts echoed back when a question falls outside the assistant's scope. */
const scopeSuggestions = [
  'How much budget is left?',
  'What is my single-claim limit?',
  'How many claims are pending review?'
]

// Intent keywords. A question is in scope ONLY when it matches one of the
// expense / budget / claim / policy branches below; everything else is declined.
const POLICY_WORDS = ['policy', 'rule', 'rules', 'workflow', 'guideline', 'requirement']
const RECEIPT_WORDS = ['receipt', 'attachment', 'attach', 'upload', 'photo', 'screenshot', 'proof']
const OVERVIEW_WORDS = [
  'overview',
  'summary',
  'summarise',
  'summarize',
  'snapshot',
  'recap',
  'rundown',
  'status',
  'everything',
  'how am i doing',
  'tell me about my'
]

/**
 * Polite, on-brand refusal for out-of-scope questions (currency rates, trivia,
 * small talk …). Deliberately does NOT leak the user's budget or claim figures,
 * and steers the conversation back to what the assistant can actually answer.
 */
function outOfScope() {
  return {
    source: 'LOCAL_RULES',
    answer:
      "That question is outside what I can help with — I'm OS Bot, so I only cover " +
      'expense claims, department budgets, your single-claim limit and company expense policy, not ' +
      'general topics like currency exchange rates or trivia. ' +
      `Try asking me: "${scopeSuggestions[0]}", "${scopeSuggestions[1]}" or "${scopeSuggestions[2]}".`
  }
}

// ---- what-if / simulate (offline projection; mirrors the backend exactly) ----

/** Projected burn at/above this percentage is reported as WARNING (not yet over). */
const WARNING_BURN_PERCENT = 80

/** First numeric token in a "what if" prompt, tolerating thousands separators. */
const SIM_AMOUNT_PATTERN = /(\d[\d,]*(?:\.\d+)?)/

/** "what if" / "simulate" intents — kept in lockstep with the backend matcher. */
const SIMULATION_WORDS = ['what if', 'what-if', 'whatif', 'simulate', 'simulation', 'what happens if']

/** Best-effort scenario label from the question text (mirrors AssistantService). */
function inferCategory(text) {
  if (has(text, ['travel', 'flight', 'trip', 'air', 'taxi', 'train', 'hotel', 'accommodation'])) {
    return 'Travel'
  }
  if (has(text, ['equipment', 'laptop', 'device', 'hardware', 'monitor', 'phone', 'gear'])) {
    return 'Equipment'
  }
  if (has(text, ['meal', 'food', 'lunch', 'dinner', 'client', 'dining', 'restaurant'])) {
    return 'Meals'
  }
  if (has(text, ['office', 'supplies', 'stationery', 'stationary'])) {
    return 'Office'
  }
  return 'Other'
}

function parseSimAmount(question) {
  const match = SIM_AMOUNT_PATTERN.exec(String(question || ''))
  if (!match) return null
  const value = Number(match[1].replace(/,/g, ''))
  return Number.isNaN(value) ? null : value
}

/**
 * Read-only "what if" projection computed from the live snapshot, producing the
 * SAME shape as the backend BudgetSimulationView plus a WHAT_IF_SIMULATOR card.
 *
 * This is the offline mirror of AssistantService.simulate(): when the assistant
 * endpoint is unreachable, a simulation prompt must still return projected figures
 * (never a plain current-budget summary). No data is ever mutated.
 */
export function simulateLocally(question, ctx = {}) {
  const { employee, budget, stats } = ctx
  const amount = parseSimAmount(question)

  if (amount == null) {
    return {
      source: 'LOCAL_RULES',
      answer:
        'Sure — tell me the amount to simulate, for example "What if I spend 1500 on travel?", ' +
        'and I will project the budget and policy impact. You can also open the What-If simulator ' +
        'on the dashboard.',
      card: null
    }
  }

  const category = inferCategory(String(question || '').toLowerCase())
  const budgetKnown = !!budget
  const total = budgetKnown ? num(budget.totalBudget) : 0
  const used = budgetKnown ? num(budget.usedBudget) : 0
  const remaining = budgetKnown ? num(budget.remainingBudget) : 0
  const singleLimit = employee?.singleLimit == null ? null : num(employee.singleLimit)

  const projectedUsed = used + amount
  const projectedRemaining = total - projectedUsed
  const burnPercent = total > 0 ? Math.round((projectedUsed * 100) / total) : 0

  const withinSingleClaimLimit = singleLimit == null || amount <= singleLimit
  const withinBudget = !budgetKnown || projectedUsed <= total

  let status = 'SAFE'
  if (!withinSingleClaimLimit || (budgetKnown && !withinBudget)) status = 'EXCEEDS_LIMIT'
  else if (budgetKnown && burnPercent >= WARNING_BURN_PERCENT) status = 'WARNING'

  const claimCount = stats?.claimCount || 0
  const pending = stats?.pending || 0
  const claimNote = claimCount
    ? ` You currently have ${claimCount} claim${claimCount === 1 ? '' : 's'} on record` +
      (pending > 0 ? ` (${pending} pending review)` : '') +
      '.'
    : ''

  const sim = `Simulating a ${money(amount)} ${category} claim: `
  const state =
    `used moves from ${money(used)} to ${money(projectedUsed)} ` +
    `(${burnPercent}% of ${money(total)}), leaving ${money(projectedRemaining)}.`

  let explanation
  if (!budgetKnown) {
    explanation =
      sim +
      'your department budget is currently unavailable, so only your single-claim limit can be ' +
      'checked' +
      (singleLimit != null ? ` (limit ${money(singleLimit)}).` : '.') +
      claimNote
  } else if (status === 'EXCEEDS_LIMIT') {
    explanation =
      singleLimit != null && amount > singleLimit
        ? sim +
          `it exceeds your single-claim limit of ${money(singleLimit)} — split it into smaller ` +
          'claims or reduce the amount.' +
          claimNote
        : sim +
          'it would push the department over budget — ' +
          state +
          ' Reduce the amount to stay within the quarterly allocation.' +
          claimNote
  } else if (status === 'WARNING') {
    explanation =
      sim +
      state +
      ` That is at or above ${WARNING_BURN_PERCENT}% of the quarterly allocation — close to the cap.` +
      claimNote
  } else {
    explanation =
      sim +
      state +
      (singleLimit != null ? ` Within your ${money(singleLimit)} single-claim limit.` : '') +
      claimNote
  }

  const simulation = {
    amount,
    category,
    currentBudgetTotal: total,
    currentUsed: used,
    currentRemaining: remaining,
    projectedUsed,
    projectedRemaining,
    projectedBurnPercent: burnPercent,
    singleClaimLimit: singleLimit,
    withinSingleClaimLimit,
    withinBudget,
    status,
    explanation
  }

  return {
    source: 'LOCAL_RULES',
    answer: explanation,
    card: { type: 'WHAT_IF_SIMULATOR', simulation }
  }
}

/** Deterministic, offline rule engine — the default answer source. */
export function answerLocally(question, ctx = {}) {
  const q = String(question || '').toLowerCase().trim()
  const { employee, budget, stats } = ctx

  // ---- what-if / simulate: ALWAYS a projection + card, never a static summary.
  // Ordered first so "what if I spend 1000 on travel" cannot fall through to the
  // "spend" branch below when the backend assistant endpoint is unreachable.
  if (has(q, SIMULATION_WORDS)) {
    return simulateLocally(question, ctx)
  }

  if (!employee) {
    return {
      source: 'LOCAL_RULES',
      answer: 'Please sign in first — I need your employee profile and department to answer budget questions.'
    }
  }

  // ---- capabilities / help ----
  if (has(q, ['help', 'what can you', 'what can i ask', 'options', 'what do you do'])) {
    return {
      source: 'LOCAL_RULES',
      answer:
        'I answer questions about your department budget (total, used, remaining), your single-claim ' +
        'limit, your claims (counts by status, totals, largest claim) and company expense policy ' +
        `(approval, rejection and receipt rules). Try: "${scopeSuggestions[0]}".`
    }
  }

  // ---- single-claim limit ----
  if (has(q, ['limit', 'cap', 'maximum', 'max per', 'single-claim', 'single claim'])) {
    return {
      source: 'LOCAL_RULES',
      answer: `Your single-claim limit is ${money(employee.singleLimit)}. Claims are created PENDING and reviewed by a manager; amounts above this limit cannot be submitted.`
    }
  }

  // ---- receipt / attachment policy ----
  if (has(q, RECEIPT_WORDS)) {
    return {
      source: 'LOCAL_RULES',
      answer:
        'A receipt or supporting file is optional when you submit a claim. Attach it on the New Claim ' +
        'screen and it is stored with the claim, then shown under ATTACHMENTS in the Claim Details ' +
        'view; claims without a receipt can still be reviewed.'
    }
  }

  // ---- approval / rejection / workflow policy ----
  if (
    (has(q, POLICY_WORDS) &&
      has(q, ['approv', 'reject', 'pending', 'review', 'claim', 'expense', 'submit'])) ||
    has(q, ['approval process', 'rejection', 'why was my claim', 'why is my claim'])
  ) {
    return {
      source: 'LOCAL_RULES',
      answer:
        'Claims follow this workflow: you submit → the claim starts PENDING_REVIEW (or APPROVED when ' +
        'it is within the auto-approve threshold) → your manager can Approve, Reject (with a reason) ' +
        'or Edit it, and you can Cancel your own pending claim at any time, which refunds any budget ' +
        `already deducted. Amounts above your single-claim limit of ${money(
          employee.singleLimit
        )} cannot be submitted.`
    }
  }

  // ---- claim summary ----
  if (has(q, ['claim', 'reimburs', 'pending', 'approved', 'reject', 'cancel', 'submission'])) {
    if (!stats.claimCount) {
      return {
        source: 'LOCAL_RULES',
        answer:
          'You have no claims on record yet. Submit one from the Claim Center and I can summarise it here.'
      }
    }
    const parts = []
    if (stats.approved) parts.push(`${stats.approved} approved`)
    if (stats.pending) parts.push(`${stats.pending} pending review`)
    if (stats.rejected) parts.push(`${stats.rejected} rejected`)
    if (stats.cancelled) parts.push(`${stats.cancelled} cancelled`)
    const largest = stats.largest
      ? ` Your largest claim is ${money(stats.largest.amount)} (${stats.largest.category}).`
      : ''
    return {
      source: 'LOCAL_RULES',
      answer: `You have ${stats.claimCount} claim${
        stats.claimCount === 1 ? '' : 's'
      }: ${parts.join(', ')}. Total requested ${money(stats.amountTotal)}.${largest}`
    }
  }

  // ---- budget: remaining ----
  if (has(q, ['remaining', 'left', 'balance', 'available', 'leftover', 'room'])) {
    if (!budget) {
      return {
        source: 'LOCAL_RULES',
        answer: 'I could not load your department budget — please make sure service-budget is running.'
      }
    }
    return {
      source: 'LOCAL_RULES',
      answer: `Your department (${budget.departmentName}) has ${money(
        budget.remainingBudget
      )} remaining for ${budget.fiscalQuarter}, out of ${money(budget.totalBudget)} allocated.`
    }
  }

  // ---- budget: used / spent ----
  if (has(q, ['used', 'spent', 'spend', 'consumed', 'consumption'])) {
    if (!budget) {
      return {
        source: 'LOCAL_RULES',
        answer: 'I could not load your department budget — please make sure service-budget is running.'
      }
    }
    return {
      source: 'LOCAL_RULES',
      answer: `You have used ${money(budget.usedBudget)} of ${money(
        budget.totalBudget
      )} (${stats.usedPercent}% consumed). Remaining: ${money(budget.remainingBudget)}.`
    }
  }

  // ---- budget: total / allocation ----
  if (has(q, ['total', 'allocated', 'allocation', 'quota'])) {
    if (!budget) {
      return {
        source: 'LOCAL_RULES',
        answer: 'I could not load your department budget — please make sure service-budget is running.'
      }
    }
    return {
      source: 'LOCAL_RULES',
      answer: `${budget.departmentName} was allocated ${money(
        budget.totalBudget
      )} for ${budget.fiscalQuarter}, of which ${money(budget.usedBudget)} is used.`
    }
  }

  // ---- budget: general ----
  if (has(q, ['budget'])) {
    if (!budget) {
      return {
        source: 'LOCAL_RULES',
        answer: 'I could not load your department budget — please make sure service-budget is running.'
      }
    }
    return { source: 'LOCAL_RULES', answer: overview(ctx) }
  }

  // ---- department / role ----
  if (has(q, ['department', 'dept', 'team'])) {
    return {
      source: 'LOCAL_RULES',
      answer: `You belong to ${employee.departmentName} as ${employee.role}.${
        budget ? ` The quarterly budget is ${money(budget.totalBudget)} for ${budget.fiscalQuarter}.` : ''
      }`
    }
  }

  // ---- explicit overview / summary of everything ----
  if (has(q, OVERVIEW_WORDS)) {
    return { source: 'LOCAL_RULES', answer: overview(ctx) }
  }

  // ---- anything else is out of scope: decline politely, never dump live data ----
  return outOfScope()
}

/**
 * Ask the assistant. The backend answers (AI or LOCAL_RULES); if the endpoint is
 * unreachable the bundled rule engine answers instead, with an explanatory notice.
 *
 * A reply may carry an interactive `card` (e.g. a WHAT_IF_SIMULATOR payload built
 * from a "what if" prompt) which is passed through untouched for the widget to render.
 */
export async function askSpendAssistant(question, ctx = {}) {
  const local = answerLocally(question, ctx)
  try {
    const reply = await askAssistant(question, {
      employee: ctx.employee,
      budget: ctx.budget,
      stats: ctx.stats
    })
    if (reply && reply.answer) {
      return {
        source: reply.source || 'LOCAL_RULES',
        answer: reply.answer,
        notice: reply.notice,
        card: reply.card || null
      }
    }
    return local
  } catch (error) {
    return {
      ...local,
      notice: `Assistant endpoint unavailable (${error.message}); used local rules instead.`
    }
  }
}
