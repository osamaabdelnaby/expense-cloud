<template>
  <!-- Teleported to <body> so no ancestor can establish a containing block that
       would scope `position: fixed` away from the viewport. The #app shell runs a
       fade-in animation whose keyframes touch `transform`, and every hover-lifted
       .tile / scroll-reveal element does too — any of them would otherwise become
       the fixed positioning context, making the widget scroll with the page. -->
  <Teleport to="body">
    <div class="spend-assistant">
      <!-- floating tab, pinned to the bottom-right corner (also the drawer anchor) -->
      <button
        type="button"
        class="sa-tab"
        :class="{ 'is-open': open }"
        aria-haspopup="dialog"
        :aria-expanded="open"
        :aria-label="t('dash.assistant')"
        :title="t('dash.assistant')"
        @click="toggle"
      >
        <span class="sa-tab-icon" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="currentColor">
            <path
              d="M12 3c5 0 9 3.4 9 7.6 0 4.2-4 7.6-9 7.6-1 0-2-.13-2.9-.38l-3.6 2.1a.5.5 0 0 1-.74-.55l.7-3.1C3.4 15.1 3 13.4 3 10.6C3 6.4 7 3 12 3z"
            />
          </svg>
        </span>
        <span class="sa-tab-label">{{ t('dash.assistant') }}</span>
        <span class="sa-tab-dot" aria-hidden="true"></span>
      </button>

      <!-- expanded: floating chat drawer, seated directly above the tab -->
      <transition name="sa-pop">
        <section
          v-if="open"
          class="sa-panel"
          role="dialog"
          aria-modal="false"
          :aria-label="t('dash.assistant')"
        >
          <header class="sa-head">
            <span class="sa-head-title">
              <span class="sa-badge" aria-hidden="true">AI</span>
              <span>{{ t('dash.assistant') }}</span>
            </span>
            <span class="sa-head-actions">
              <span class="sa-src mono-label" :class="mode === 'AI' ? 'is-ai' : 'is-local'">
                {{ mode === 'AI' ? t('dash.aiEndpoint') : t('dash.localRules') }}
              </span>
              <button
                v-if="messages.length"
                type="button"
                class="sa-icon-btn"
                :aria-label="t('dash.clearHistory')"
                :title="t('dash.clearHistory')"
                @click="clearHistory"
              >
                <svg viewBox="0 0 24 24" width="15" height="15" fill="currentColor" aria-hidden="true">
                  <path
                    d="M6 19a2 2 0 0 0 2 2h8a2 2 0 0 0 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z"
                  />
                </svg>
              </button>
              <button
                type="button"
                class="sa-icon-btn"
                :aria-label="minimizeLabel"
                :title="minimizeLabel"
                @click="minimize"
              >
                <svg viewBox="0 0 24 24" width="16" height="16" fill="currentColor" aria-hidden="true">
                  <path d="M6 10h12v2H6z" />
                </svg>
              </button>
              <button
                type="button"
                class="sa-icon-btn"
                :aria-label="closeLabel"
                :title="closeLabel"
                @click="closePanel"
              >
                <svg viewBox="0 0 24 24" width="15" height="15" fill="currentColor" aria-hidden="true">
                  <path
                    d="M18.3 5.71 12 12l6.3 6.29-1.41 1.42L10.59 13.4 4.3 19.71 2.89 18.3 9.18 12 2.89 5.71 4.3 4.29l6.29 6.3 6.3-6.3z"
                  />
                </svg>
              </button>
            </span>
          </header>

          <div class="sa-chips">
            <button
              v-for="prompt in quickPrompts"
              :key="prompt"
              type="button"
              class="sa-chip"
              :disabled="loading"
              @click="ask(prompt)"
            >
              {{ prompt }}
            </button>
          </div>

          <div ref="threadRef" class="sa-thread">
            <div v-if="historyLoading" class="sa-thread-empty">
              {{ t('dash.historyLoading') }}
            </div>
            <div v-else-if="!messages.length" class="sa-thread-empty">
              {{ t('dash.threadEmpty') }}
            </div>
            <div
              v-for="(message, index) in messages"
              :key="index"
              class="sa-msg"
              :class="`sa-msg-${message.role}`"
            >
              <span v-if="message.role === 'assistant'" class="sa-avatar ai" aria-hidden="true">
                <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor">
                  <path d="M12 2.6l1.9 5.1 5.1 1.9-5.1 1.9L12 16.6l-1.9-5.1L5 9.6l5.1-1.9L12 2.6z" />
                  <path d="M19 15l.9 2.4L22.3 18l-2.4.9L19 21.3l-.9-2.4-2.4-.9 2.4-.9L19 15z" opacity="0.7" />
                </svg>
              </span>
              <div class="sa-col" :class="{ 'has-card': hasSimulationCard(message) }">
                <div class="sa-bubble">
                  <p class="sa-text">{{ message.text }}</p>
                  <span v-if="message.notice" class="sa-notice">{{ message.notice }}</span>
                </div>
                <!-- Interactive card built server-side from a "what if" prompt. -->
                <SimulationCard
                  v-if="hasSimulationCard(message)"
                  :simulation="message.card.simulation"
                  compact
                />
              </div>
              <span v-if="message.role === 'user'" class="sa-avatar me" aria-hidden="true">
                {{ userInitial }}
              </span>
            </div>

            <div v-if="loading" class="sa-msg sa-msg-assistant">
              <span class="sa-avatar ai" aria-hidden="true">
                <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor">
                  <path d="M12 2.6l1.9 5.1 5.1 1.9-5.1 1.9L12 16.6l-1.9-5.1L5 9.6l5.1-1.9L12 2.6z" />
                </svg>
              </span>
              <div class="sa-bubble sa-typing" aria-label="Thinking">
                <span></span><span></span><span></span>
              </div>
            </div>
          </div>

          <div class="sa-ask">
            <el-input
              v-model="input"
              :placeholder="t('dash.askPlaceholder')"
              :disabled="loading"
              @keyup.enter="ask()"
            />
            <el-button type="primary" round :loading="loading" @click="ask()">
              {{ t('dash.ask') }}
            </el-button>
          </div>
        </section>
      </transition>
    </div>
  </Teleport>
</template>

<script setup>
/**
 * Floating "Spend Assistant" — a persistent, collapsible chat drawer mounted once
 * in the authenticated shell (see App.vue). It reuses the exact same assistant
 * engine as before (utils/spendAssistant.js: same quick prompts, same opt-in
 * external AI endpoint, same deterministic local rule fallback), so nothing about
 * the answer logic changed — only where and how the widget is presented.
 *
 * Because the component lives outside <router-view>, the conversation history and
 * open/closed state survive navigation between every route.
 */
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { askSpendAssistant, buildSpendContext, quickPrompts } from '../utils/spendAssistant'
import { clearChatHistory, fetchChatHistory, getAssistantStatus } from '../api/assistant'
import { budgetMeta, budgetState, claimsState, loadBudget, loadClaims } from '../utils/cloudStore'
import { getEmployee } from '../utils/session'
import { t } from '../utils/i18n'
import SimulationCard from './SimulationCard.vue'

const route = useRoute()
const router = useRouter()

const open = ref(false)
const input = ref('')
const loading = ref(false)
const messages = ref([])
const threadRef = ref(null)
// True while the persisted conversation for the active user is being fetched.
const historyLoading = ref(false)
// Active answer engine, resolved from the backend on mount: 'AI' when an API key
// is configured server-side, otherwise 'LOCAL_RULES'.
const mode = ref('LOCAL_RULES')

// Tab tooltips stay in English to avoid widening the 5-locale bundle for two labels.
const minimizeLabel = 'Minimize'
const closeLabel = 'Close'

// localStorage is not reactive: refresh the cached employee on every navigation so
// the answers always reflect the signed-in user (mirrors App.vue's own watcher).
const employee = ref(getEmployee())
watch(
  () => route.fullPath,
  () => {
    employee.value = getEmployee()
  }
)

// The saved conversation belongs to exactly one user. When the active identity
// changes — a fresh login, a sign-out or an account switch — discard the in-memory
// thread immediately and load the new user's history, so no message ever leaks
// across accounts. (The id is stable across ordinary route navigation.)
watch(
  () => employee.value?.id,
  (id, previousId) => {
    if (id === previousId) return
    loadHistory()
  }
)

const userInitial = computed(() => {
  const name = (employee.value?.empName || '').trim()
  if (name) return name.charAt(0).toUpperCase()
  return (employee.value?.empCode || 'ME').slice(0, 2).toUpperCase()
})

/** True when an assistant turn carries a renderable WHAT_IF_SIMULATOR payload. */
function hasSimulationCard(message) {
  return (
    message?.role === 'assistant' &&
    message.card?.type === 'WHAT_IF_SIMULATOR' &&
    !!message.card.simulation
  )
}

function buildContext() {
  return buildSpendContext({
    employee: employee.value,
    budget: budgetMeta.loaded ? budgetState : null,
    claims: claimsState.list
  })
}

/** Best-effort warm-up so the assistant has budget/claim data on any route. */
async function ensureContext() {
  try {
    if (!budgetMeta.loaded) await loadBudget()
  } catch {
    /* offline / provider down — the rule engine degrades gracefully */
  }
  try {
    if (!claimsState.list.length) await loadClaims()
  } catch {
    /* offline / provider down — the rule engine degrades gracefully */
  }
}

function scrollThread() {
  nextTick(() => {
    const el = threadRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

function openPanel() {
  open.value = true
  ensureContext()
  // Deterministically re-hydrate from the server every time the drawer opens, so the
  // thread always reflects what is persisted for the ACTIVE user — independent of any
  // in-memory state. This is what makes sign-out → sign-in (and account switches) show
  // the correct history even if the widget was remounted or its request previously
  // resolved to an empty/unauthorised result.
  loadHistory()
  scrollThread()
}

function minimize() {
  open.value = false
}

function closePanel() {
  open.value = false
}

/** The floating tab stays visible while the drawer is open, so it toggles. */
function toggle() {
  if (open.value) minimize()
  else openPanel()
}

async function ask(preset) {
  if (loading.value) return
  const question = (typeof preset === 'string' ? preset : input.value).trim()
  if (!question) return

  messages.value.push({ role: 'user', text: question })
  input.value = ''
  scrollThread()

  loading.value = true
  try {
    const result = await askSpendAssistant(question, buildContext())
    messages.value.push({
      role: 'assistant',
      text: result.answer,
      notice: result.notice,
      // Interactive WHAT_IF_SIMULATOR payload (built server-side from a "what if" prompt).
      card: result.card || null
    })
  } catch (error) {
    messages.value.push({
      role: 'assistant',
      text: error.message || 'Sorry, I could not answer that right now.'
    })
  } finally {
    loading.value = false
    scrollThread()
  }
}

/** Jump to the full interactive What-If simulator on the dashboard. */
function openSimulator() {
  open.value = false
  if (route.path !== '/dashboard') router.push('/dashboard')
}

/**
 * Load the active user's persisted conversation from
 * /service-claim/claim/assistant/history (gateway :7000) into the thread.
 *
 * A monotonically increasing request id discards any stale response that resolves
 * after the user has already switched accounts, so a slow reply can never overwrite
 * the new user's history.
 */
let historyRequestId = 0

async function loadHistory() {
  const userId = employee.value?.id
  const requestId = (historyRequestId += 1)

  messages.value = []
  if (!userId) {
    historyLoading.value = false
    return
  }

  historyLoading.value = true
  try {
    const list = await fetchChatHistory()
    if (requestId !== historyRequestId) return
    messages.value = (Array.isArray(list) ? list : []).map((item) => ({
      role: item.role === 'user' ? 'user' : 'assistant',
      text: item.content,
      notice: null
    }))
  } catch {
    if (requestId === historyRequestId) messages.value = []
  } finally {
    if (requestId === historyRequestId) {
      historyLoading.value = false
      scrollThread()
    }
  }
}

/** Clear the signed-in user's saved conversation after an explicit confirmation. */
async function clearHistory() {
  try {
    await ElMessageBox.confirm(
      t('dash.clearHistoryConfirm'),
      t('dash.clearHistory'),
      { type: 'warning', confirmButtonText: t('dash.clearHistory'), cancelButtonText: t('common.cancel') }
    )
  } catch {
    return // dismissed — keep the conversation
  }
  try {
    await clearChatHistory()
    messages.value = []
  } catch (error) {
    ElMessage.error(error.message || 'Failed to clear conversation history')
  }
}

/** Reflect the engine the backend will actually use (AI vs LOCAL RULES). */
async function refreshMode() {
  try {
    const status = await getAssistantStatus()
    if (status && status.mode) mode.value = status.mode
  } catch {
    /* endpoint down — keep the safe LOCAL_RULES default */
  }
}

onMounted(() => {
  // Warm the context once so the very first question is already data-aware.
  ensureContext()
  refreshMode()
  // Hydrate the persisted, per-user conversation for the signed-in user.
  loadHistory()
})
</script>

<style scoped>
/* ---------- collapsed floating tab ---------- */
.sa-tab {
  /* !important + teleport-to-body keep this pinned to the real viewport even if
     an ancestor applies a transform / filter / contain containing block. */
  position: fixed !important;
  right: 24px;
  bottom: 24px;
  z-index: 9999;
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 11px 16px;
  border-radius: 999px;
  cursor: pointer;
  color: #ffffff;
  background: linear-gradient(140deg, #6366f1, #4f46e5);
  border: 1px solid rgba(255, 255, 255, 0.22);
  box-shadow: 0 16px 34px -16px rgba(49, 46, 129, 0.85), 0 2px 8px -4px rgba(37, 41, 74, 0.4);
  /* airy, cloud-like ambient drift — pure transform, so it never reflows or
     scrolls; the button stays anchored to the bottom-right corner. */
  animation: spendCloudDrift 7.5s ease-in-out infinite alternate;
  transition: box-shadow 0.24s ease, background 0.2s ease;
  will-change: transform;
}

/* gentle ~6px vertical / ~3px horizontal cloud drift */
@keyframes spendCloudDrift {
  0% {
    transform: translate3d(0, 0, 0);
  }
  50% {
    transform: translate3d(-3px, -3px, 0);
  }
  100% {
    transform: translate3d(3px, -6px, 0);
  }
}

/* the drift eases off the moment the user interacts, and while the chat is open */
.sa-tab:hover,
.sa-tab:focus-visible,
.sa-tab:active,
.sa-tab.is-open {
  animation-play-state: paused;
}

.sa-tab:hover {
  box-shadow: 0 20px 40px -16px rgba(49, 46, 129, 0.9), 0 2px 10px -4px rgba(37, 41, 74, 0.45);
}

/* read as "active" while the drawer above it is open */
.sa-tab.is-open {
  background: linear-gradient(140deg, #4f46e5, #4338ca);
}

.sa-tab-icon {
  display: grid;
  place-items: center;
}

.sa-tab-label {
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.01em;
  white-space: nowrap;
}

/* subtle "online" status indicator */
.sa-tab-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: #86efac;
  box-shadow: 0 0 0 2px rgba(134, 239, 172, 0.35);
  animation: sa-pulse 1.9s ease-in-out infinite;
}

@keyframes sa-pulse {
  0%,
  100% {
    opacity: 1;
    box-shadow: 0 0 0 2px rgba(134, 239, 172, 0.35);
  }
  50% {
    opacity: 0.6;
    box-shadow: 0 0 0 5px rgba(134, 239, 172, 0.12);
  }
}

/* ---------- expanded floating panel ---------- */
.sa-panel {
  /* pinned to the viewport, seated just above the floating tab (24px + tab height) */
  position: fixed !important;
  right: 24px;
  bottom: 80px;
  z-index: 9999;
  display: flex;
  flex-direction: column;
  width: 380px;
  max-width: calc(100vw - 32px);
  height: 560px;
  max-height: calc(100vh - 110px);
  overflow: hidden;
  background: var(--ec-surface);
  border: 1px solid var(--ec-border);
  border-radius: 16px;
  box-shadow: var(--ec-shadow-lg);
  /* the drawer is a static surface — it must never inherit the tab's drift */
  animation: none;
}

.sa-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 12px 14px;
  border-bottom: 1px solid var(--ec-border);
  background: var(--ec-surface-2);
}

.sa-head-title {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  font-size: 13px;
  font-weight: 700;
  color: var(--ec-text);
}

.sa-badge {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  flex: 0 0 auto;
  border-radius: 8px;
  font-family: var(--ec-mono);
  font-size: 9.5px;
  font-weight: 700;
  letter-spacing: 0.04em;
  color: #ffffff;
  background: linear-gradient(140deg, #818cf8, #4f46e5);
  box-shadow: 0 6px 14px -7px rgba(79, 70, 229, 0.8);
}

.sa-head-actions {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.sa-src {
  margin-inline-end: 4px;
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 9.5px;
  white-space: nowrap;
  text-transform: uppercase;
  letter-spacing: 0.05em;
  color: var(--ec-text-dim);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

/* mode pill: filled indigo when an LLM is active, muted for local rules */
.sa-src.is-ai {
  color: #4338ca;
  background: rgba(99, 102, 241, 0.14);
  border-color: rgba(99, 102, 241, 0.35);
}

.sa-src.is-local {
  color: var(--ec-text-faint);
}

.sa-icon-btn {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  cursor: pointer;
  color: var(--ec-text-dim);
  background: transparent;
  border: 1px solid transparent;
  transition: background 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.sa-icon-btn:hover {
  color: var(--ec-cobalt-bright);
  background: var(--ec-cobalt-soft);
  border-color: rgba(79, 70, 229, 0.35);
}

.sa-icon-btn:active {
  transform: scale(0.94);
}

.sa-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  padding: 12px 14px 4px;
}

.sa-chip {
  padding: 6px 11px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 500;
  cursor: pointer;
  color: var(--ec-text-dim);
  background: var(--ec-surface-2);
  border: 1px solid var(--ec-border);
  transition: background 0.2s ease, border-color 0.2s ease, color 0.2s ease,
    transform 0.18s var(--ec-ease-spring);
}

.sa-chip:hover:not(:disabled) {
  color: var(--ec-cobalt-bright);
  border-color: rgba(79, 70, 229, 0.45);
  background: var(--ec-cobalt-soft);
  transform: translateY(-1px);
}

.sa-chip:active:not(:disabled) {
  transform: scale(0.97);
}

.sa-chip:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.sa-thread {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  margin: 10px 14px;
  padding: 14px;
  overflow-y: auto;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
  font-variant-numeric: tabular-nums;
  scroll-behavior: smooth;
}

.sa-thread-empty {
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--ec-text-faint);
}

.sa-msg {
  display: flex;
  align-items: flex-end;
  gap: 8px;
  animation: sa-msg-in 0.26s var(--ec-ease-out) both;
}

@keyframes sa-msg-in {
  from {
    opacity: 0;
    transform: translateY(6px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

.sa-msg-user {
  justify-content: flex-end;
}

.sa-avatar {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  flex: 0 0 auto;
  border-radius: 8px;
  font-family: var(--ec-mono);
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
}

.sa-avatar.ai {
  color: #ffffff;
  background: linear-gradient(140deg, #818cf8, #4f46e5);
  box-shadow: 0 6px 14px -7px rgba(79, 70, 229, 0.8);
}

.sa-avatar.me {
  color: #312e81;
  background: linear-gradient(140deg, #e0e7ff, #c7d2fe);
}

.sa-bubble {
  max-width: 82%;
  padding: 9px 12px;
  border-radius: 13px;
  font-size: 12.5px;
  line-height: 1.55;
  box-shadow: var(--ec-shadow);
}

/* Wraps the bubble (and any interactive card) so a WHAT_IF_SIMULATOR card can
   sit beneath the text without breaking the avatar/bubble row layout. */
.sa-col {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
  max-width: 82%;
}

.sa-col.has-card {
  max-width: 100%;
  width: 100%;
}

.sa-col .sa-bubble {
  max-width: none;
}

.sa-msg-user .sa-bubble {
  color: #ffffff;
  background: var(--ec-cobalt);
  border: 1px solid var(--ec-cobalt);
  border-bottom-right-radius: 4px;
}

.sa-msg-assistant .sa-bubble {
  color: var(--ec-text);
  background: var(--ec-surface);
  border: 1px solid var(--ec-border);
  border-bottom-left-radius: 4px;
}

[dir='rtl'] .sa-msg-user .sa-bubble {
  border-bottom-right-radius: 13px;
  border-bottom-left-radius: 4px;
}

[dir='rtl'] .sa-msg-assistant .sa-bubble {
  border-bottom-left-radius: 13px;
  border-bottom-right-radius: 4px;
}

.sa-text {
  margin: 0;
}

.sa-notice {
  display: block;
  margin-top: 6px;
  font-size: 10.5px;
  color: var(--ec-text-faint);
}

/* typing indicator */
.sa-typing {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 11px 12px;
}

.sa-typing span {
  width: 6px;
  height: 6px;
  border-radius: 999px;
  background: var(--ec-text-faint);
  animation: sa-typing 1.2s ease-in-out infinite;
}

.sa-typing span:nth-child(2) {
  animation-delay: 0.15s;
}

.sa-typing span:nth-child(3) {
  animation-delay: 0.3s;
}

@keyframes sa-typing {
  0%,
  60%,
  100% {
    opacity: 0.35;
    transform: translateY(0);
  }
  30% {
    opacity: 1;
    transform: translateY(-3px);
  }
}

.sa-ask {
  display: flex;
  gap: 8px;
  padding: 12px 14px 14px;
  border-top: 1px solid var(--ec-border);
}

.sa-ask .el-input {
  flex: 1 1 auto;
  min-width: 0;
}

/* pop / collapse animation */
.sa-pop-enter-active {
  transition: opacity 0.2s var(--ec-ease-out), transform 0.24s var(--ec-ease-spring);
}

.sa-pop-leave-active {
  transition: opacity 0.14s ease, transform 0.14s ease;
}

.sa-pop-enter-from,
.sa-pop-leave-to {
  opacity: 0;
  transform: translateY(12px) scale(0.98);
}

/* RTL: pin the widget to the trailing (left) edge */
[dir='rtl'] .sa-tab,
[dir='rtl'] .sa-panel {
  right: auto;
  left: 24px;
}

/* small screens: the drawer spans the viewport width, still above the tab */
@media (max-width: 640px) {
  .sa-tab {
    right: 12px;
    bottom: 12px;
  }

  .sa-panel {
    right: 12px;
    left: 12px;
    bottom: 66px;
    width: auto;
    max-width: none;
    height: auto;
    max-height: calc(100vh - 90px);
  }

  [dir='rtl'] .sa-tab,
  [dir='rtl'] .sa-panel {
    right: auto;
    left: 12px;
  }
}

/* respect the OS-level motion preference: hold the tab perfectly still */
@media (prefers-reduced-motion: reduce) {
  .sa-tab {
    animation: none;
  }
}
</style>
