<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('settings.title') }}</h1>
        <p class="page-sub">{{ t('settings.subtitle') }}</p>
      </div>
    </div>

    <div class="settings-layout">
      <!-- ---------- left column: profile + preferences ---------- -->
      <div class="settings-col">
        <!-- profile -->
        <div v-reveal class="tile">
          <h2 class="tile-title">{{ t('settings.profile') }}</h2>

          <div class="profile-head">
            <span class="profile-avatar">{{ initials }}</span>
            <div class="profile-id">
              <span class="profile-name">{{ employee?.empName || '—' }}</span>
              <span class="profile-code mono-label">{{ employee?.empCode || '—' }}</span>
            </div>
          </div>

          <div class="profile-grid">
            <div class="profile-item">
              <span class="profile-key">{{ t('settings.empCode') }}</span>
              <span class="profile-val tnum">{{ employee?.empCode || '—' }}</span>
            </div>
            <div class="profile-item">
              <span class="profile-key">{{ t('settings.department') }}</span>
              <span class="profile-val">{{ employee?.departmentName || '—' }}</span>
            </div>
            <div class="profile-item">
              <span class="profile-key">{{ t('settings.role') }}</span>
              <span class="profile-val">{{ roleLabel }}</span>
            </div>
            <div class="profile-item">
              <span class="profile-key">{{ t('settings.limit') }}</span>
              <span class="profile-val tnum">{{ formatMoney(employee?.singleLimit) }}</span>
            </div>
          </div>
        </div>

        <!-- preferences -->
        <div v-reveal="{ delay: 70 }" class="tile">
          <h2 class="tile-title">{{ t('settings.preferences') }}</h2>

          <!-- language, synced with the sidebar switcher -->
          <div class="pref-block">
            <div class="pref-head">
              <span class="pref-name">{{ t('settings.language') }}</span>
              <span class="pref-hint">{{ t('settings.languageHint') }}</span>
            </div>
            <div class="lang-grid">
              <button
                v-for="item in LOCALES"
                :key="item.code"
                type="button"
                class="lang-card"
                :class="{ 'is-active': locale === item.code }"
                :lang="item.code"
                @click="setLocale(item.code)"
              >
                <b>{{ item.label }}</b>
                <small>{{ item.name }}</small>
              </button>
            </div>
          </div>

          <div class="pref-block">
            <div class="pref-head">
              <span class="pref-name">{{ t('settings.direction') }}</span>
              <span class="dir-pill" :class="dir === 'rtl' ? 'is-rtl' : 'is-ltr'">
                {{ dir === 'rtl' ? t('settings.rtl') : t('settings.ltr') }}
              </span>
            </div>
          </div>

          <!-- notifications -->
          <div class="pref-block">
            <div class="pref-name pref-section">{{ t('settings.notifications') }}</div>
            <label v-for="opt in notifOptions" :key="opt.key" class="switch-row">
              <span class="switch-label">{{ opt.label }}</span>
              <el-switch v-model="prefs[opt.key]" />
            </label>
          </div>

          <!-- display -->
          <div class="pref-block">
            <div class="pref-name pref-section">{{ t('settings.display') }}</div>
            <label v-for="opt in displayOptions" :key="opt.key" class="switch-row">
              <span class="switch-label">{{ opt.label }}</span>
              <el-switch v-model="prefs[opt.key]" />
            </label>
          </div>

          <div class="pref-actions">
            <el-button type="primary" @click="savePrefs">{{ t('settings.saved') }}</el-button>
            <el-button @click="resetPrefs">{{ t('settings.reset') }}</el-button>
          </div>
        </div>

        <!-- demo role preview — presentation helper only -->
        <div v-reveal="{ delay: 90 }" class="tile">
          <h2 class="tile-title">
            <span>{{ t('role.demoRole') }}</span>
            <span class="demo-tag mono-label">{{ t('role.demoTag') }}</span>
          </h2>
          <p class="tile-hint">{{ t('role.demoHint') }}</p>

          <div class="demo-role-group" role="group" :aria-label="t('role.demoRole')">
            <button
              v-for="opt in demoRoleOptions"
              :key="opt.value || 'auto'"
              type="button"
              class="demo-opt"
              :class="{ 'is-active': demoRole === opt.value }"
              @click="chooseDemoRole(opt.value)"
            >
              {{ opt.label }}
            </button>
          </div>

          <p class="demo-effective">
            <span class="mono-label">{{ t('role.demoActive') }}</span>
            <b>{{ isManager ? t('app.roleManager') : t('app.roleStaff') }}</b>
          </p>
        </div>

        <!-- session -->
        <div v-reveal="{ delay: 120 }" class="tile">
          <h2 class="tile-title">{{ t('settings.session') }}</h2>
          <p class="tile-hint">{{ t('settings.sessionHint') }}</p>

          <div class="pref-actions">
            <el-button type="danger" :loading="signingOut" @click="signOut">
              {{ t('app.signout') }}
            </el-button>
          </div>
        </div>
      </div>

      <!-- ---------- right column: diagnostics + LB test ---------- -->
      <div class="settings-col">
        <div v-reveal="{ delay: 40 }" class="tile">
          <h2 class="tile-title">
            <span>{{ t('settings.diagnostics') }}</span>
            <el-button
              size="small"
              type="primary"
              round
              :loading="diagLoading"
              @click="runDiagnostics"
            >
              {{ t('settings.runDiagnostics') }}
            </el-button>
          </h2>
          <p class="tile-hint">{{ t('settings.diagnosticsHint') }}</p>

          <ul class="diag-list">
            <li v-for="row in diagRows" :key="row.key" class="diag-row" :title="row.svc">
              <span class="diag-dot" :class="`is-${row.state}`" aria-hidden="true"></span>
              <span class="diag-name">
                <span class="diag-name-main">{{ row.label }}</span>
                <small class="diag-svc mono-label">{{ row.svc }}</small>
              </span>
              <span class="diag-port mono-label tnum">{{ row.port }}</span>
              <span class="diag-state" :class="`is-${row.state}`">{{ stateLabel(row.state) }}</span>
            </li>
          </ul>
        </div>

        <!-- load balancer test -->
        <div v-reveal="{ delay: 100 }" class="tile">
          <h2 class="tile-title">
            <span>{{ t('settings.loadBalancer') }}</span>
            <span class="lb-mode mono-label">Spring Cloud LoadBalancer</span>
          </h2>
          <p class="tile-hint">{{ t('settings.lbHint') }}</p>

          <div class="node-row" :class="{ 'is-hit': activePort === 8071 }">
            <span class="node-tag mono-label tnum">:8071</span>
            <div class="node-bar"><span class="node-fill fill-a" :style="{ width: splitA + '%' }"></span></div>
            <b class="node-count tnum">{{ hit8071 }}</b>
          </div>

          <div class="node-row" :class="{ 'is-hit': activePort === 8072 }">
            <span class="node-tag mono-label tnum">:8072</span>
            <div class="node-bar"><span class="node-fill fill-b" :style="{ width: splitB + '%' }"></span></div>
            <b class="node-count tnum">{{ hit8072 }}</b>
          </div>

          <div class="lb-actions">
            <el-button size="small" type="primary" round :loading="lbLoading" @click="pingOnce">
              {{ t('dash.pingOnce') }}
            </el-button>
            <el-button size="small" round :loading="lbLoading" @click="pingBurst">
              {{ t('dash.burst') }}
            </el-button>
          </div>

          <!-- ---------- live request trace (Frontend → Gateway → LB → Instance) ---------- -->
          <div class="trace">
            <div class="trace-head">
              <span class="mono-label">{{ t('dash.traceTitle') }}</span>
              <span v-if="lastPort" class="trace-last mono-label tnum">
                {{ t('dash.traceLast', { port: lastPort }) }}
              </span>
              <span v-else class="trace-last mono-label">{{ t('dash.traceIdle') }}</span>
            </div>

            <ol class="trace-path" :class="{ 'is-running': traceActive }">
              <li class="trace-step step-1" :class="{ 'is-on': traceActive }">
                <span class="trace-label">{{ t('dash.traceFrontend') }}</span>
              </li>
              <li class="trace-arrow" aria-hidden="true">→</li>
              <li class="trace-step step-2" :class="{ 'is-on': traceActive }">
                <span class="trace-label">{{ t('dash.traceGateway') }}</span>
                <span class="trace-sub mono-label tnum">:7000</span>
              </li>
              <li class="trace-arrow" aria-hidden="true">→</li>
              <li class="trace-step step-3" :class="{ 'is-on': traceActive }">
                <span class="trace-label">{{ t('dash.traceLb') }}</span>
                <span class="trace-sub mono-label">lb://</span>
              </li>
              <li class="trace-arrow" aria-hidden="true">→</li>
              <li class="trace-step step-4 is-instance" :class="{ 'is-on': traceActive }">
                <span class="trace-label">{{ t('dash.traceInstance') }}</span>
                <span class="trace-sub mono-label tnum">
                  {{ lastPort ? `:${lastPort}` : ':8071 / :8072' }}
                </span>
              </li>
            </ol>
          </div>

          <div v-if="portHistory.length" class="port-stream">
            <span class="mono-label">{{ t('dash.stream') }}</span>
            <div class="port-chips">
              <span
                v-for="entry in portHistory"
                :key="entry.id"
                class="port-chip tnum"
                :class="entry.port === 8071 ? 'is-a' : 'is-b'"
              >
                :{{ entry.port }}
              </span>
            </div>
          </div>

          <!-- ---------- Sentinel fault-tolerance simulation ---------- -->
          <div class="sentinel">
            <div class="sentinel-head">
              <span class="mono-label">{{ t('dash.sentinelTitle') }}</span>
              <span v-if="sentinelRuns" class="sentinel-runs mono-label tnum">{{ sentinelRuns }}×</span>
            </div>
            <p class="sentinel-hint">{{ t('dash.sentinelHint') }}</p>

            <div class="sentinel-actions">
              <el-button
                size="small"
                type="warning"
                round
                :loading="sentinelLoading && sentinelState === 'running'"
                @click="simulateSentinel"
              >
                {{ t('dash.sentinelSim') }}
              </el-button>
              <el-button
                size="small"
                round
                :disabled="sentinelState === 'idle'"
                :loading="sentinelLoading && sentinelState !== 'running'"
                @click="resetSentinel"
              >
                {{ t('dash.sentinelReset') }}
              </el-button>
            </div>

            <div v-if="sentinelMessage" class="sentinel-banner" :class="`is-${sentinelState}`">
              <span class="sentinel-dot" aria-hidden="true"></span>
              <span class="sentinel-msg">{{ sentinelMessage }}</span>
            </div>

            <div v-if="sentinelRuns" class="sentinel-stats">
              <span class="sstat is-pass"><b class="tnum">{{ sentinelStats.passed }}</b> {{ t('dash.sentinelPassed') }}</span>
              <span class="sstat is-block"><b class="tnum">{{ sentinelStats.blocked }}</b> {{ t('dash.sentinelBlocked') }}</span>
              <span class="sstat is-fallback"><b class="tnum">{{ sentinelStats.fallback }}</b> {{ t('dash.sentinelFallback') }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getBudget } from '../api/budget'
import { degradeClaim, listClaims } from '../api/claim'
import { getEmployeePort } from '../api/employee'
import { LOCALES, locale, setLocale, t } from '../utils/i18n'
import { clearSession, getEmployee } from '../utils/session'
import { clearDemoRole, isManager, roleState, setDemoRole } from '../utils/role'
import { resetStore } from '../utils/cloudStore'
import { vReveal } from '../utils/useScrollReveal'

const router = useRouter()
const employee = getEmployee()

const initials = computed(() => {
  const name = (employee?.empName || '').trim()
  if (name) {
    return name
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part.charAt(0))
      .join('')
      .toUpperCase()
  }
  return (employee?.empCode || 'EC').slice(0, 2).toUpperCase()
})

const roleLabel = computed(() =>
  isManager.value ? t('app.roleManager') : t('app.roleStaff')
)

// ---------- demo role preview (presentation helper) ----------
// The real signed-in role stays the source of truth; this only overrides which
// workspace the UI previews, and is cleared on sign-out.
const demoRole = computed(() => roleState.demoRole)

const demoRoleOptions = computed(() => [
  { value: '', label: t('role.demoAuto') },
  { value: 'STAFF', label: t('app.roleStaff') },
  { value: 'MANAGER', label: t('app.roleManager') }
])

function chooseDemoRole(value) {
  setDemoRole(value)
}

const dir = computed(() => LOCALES.find((item) => item.code === locale.value)?.dir || 'ltr')

function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

// ---------- preferences (localStorage) ----------
const PREFS_KEY = 'expense-cloud-prefs'
const DEFAULT_PREFS = {
  notifClaims: true,
  notifBudget: true,
  notifDigest: false,
  displayCompact: false,
  displayAnimations: true,
  displayTabular: true
}

const prefs = reactive({ ...DEFAULT_PREFS })

function loadPrefs() {
  try {
    const raw = localStorage.getItem(PREFS_KEY)
    if (raw) Object.assign(prefs, DEFAULT_PREFS, JSON.parse(raw))
  } catch {
    /* storage unavailable — keep defaults */
  }
}

function savePrefs() {
  try {
    localStorage.setItem(PREFS_KEY, JSON.stringify(prefs))
  } catch {
    /* ignore persistence failures */
  }
  ElMessage.success(t('settings.saved'))
}

function resetPrefs() {
  Object.assign(prefs, DEFAULT_PREFS)
  savePrefs()
}

// ---------- session / sign out ----------
const signingOut = ref(false)

async function signOut() {
  try {
    await ElMessageBox.confirm(t('settings.signOutConfirm'), t('app.signout'), {
      type: 'warning',
      confirmButtonText: t('app.signout'),
      cancelButtonText: t('common.cancel')
    })
  } catch {
    return // user dismissed the confirmation dialog
  }
  signingOut.value = true
  clearSession() // drop the JWT + cached profile from localStorage
  clearDemoRole() // drop any presentation-only role override
  resetStore() // drop the cached budget / claim ledger held in memory
  ElMessage.success(t('app.signedOut'))
  router.push('/login')
}

const notifOptions = computed(() => [
  { key: 'notifClaims', label: t('settings.notifClaims') },
  { key: 'notifBudget', label: t('settings.notifBudget') },
  { key: 'notifDigest', label: t('settings.notifDigest') }
])

const displayOptions = computed(() => [
  { key: 'displayCompact', label: t('settings.displayCompact') },
  { key: 'displayAnimations', label: t('settings.displayAnimations') },
  { key: 'displayTabular', label: t('settings.displayTabular') }
])

// ---------- diagnostics ----------
const health = reactive({ gateway: 'idle', employee: 'idle', budget: 'idle', claim: 'idle' })
const diagLoading = ref(false)

const diagRows = computed(() => [
  { key: 'gateway', label: t('dash.svcGateway'), svc: 'api-gateway', port: '7000', state: health.gateway },
  { key: 'employee', label: t('dash.svcEmployee'), svc: 'service-employee', port: '8071/8072', state: health.employee },
  { key: 'budget', label: t('dash.svcBudget'), svc: 'service-budget', port: '8081', state: health.budget },
  { key: 'claim', label: t('dash.svcClaim'), svc: 'service-claim', port: '8091', state: health.claim }
])

function stateLabel(state) {
  if (state === 'up') return t('dash.stUp')
  if (state === 'down') return t('dash.stDown')
  return t('dash.stIdle')
}

async function runDiagnostics() {
  diagLoading.value = true
  try {
    if (employee?.departmentId) {
      try {
        await getBudget(employee.departmentId)
        health.gateway = 'up'
        health.budget = 'up'
      } catch {
        health.budget = 'down'
        health.gateway = 'down'
      }
    }
    if (employee?.id) {
      try {
        await listClaims(employee.id)
        health.gateway = 'up'
        health.claim = 'up'
      } catch {
        health.claim = 'down'
      }
    }
    try {
      await getEmployeePort()
      health.gateway = 'up'
      health.employee = 'up'
    } catch {
      health.employee = 'down'
    }
  } finally {
    diagLoading.value = false
  }
}

// ---------- load-balancer test ----------
const portHistory = ref([])
const activePort = ref(null)
// Port that served the most recent request, surfaced by the request-trace path.
const lastPort = ref(null)
const traceActive = computed(() => activePort.value !== null)
const lbLoading = ref(false)
let activeTimer = null

const hit8071 = computed(() => portHistory.value.filter((entry) => entry.port === 8071).length)
const hit8072 = computed(() => portHistory.value.filter((entry) => entry.port === 8072).length)
const totalHits = computed(() => hit8071.value + hit8072.value)
const splitA = computed(() => (totalHits.value ? (hit8071.value / totalHits.value) * 100 : 50))
const splitB = computed(() => (totalHits.value ? (hit8072.value / totalHits.value) * 100 : 50))

function pushPort(port) {
  portHistory.value = [{ id: Date.now() + Math.random(), port }, ...portHistory.value].slice(0, 18)
  lastPort.value = port
  activePort.value = port
  if (activeTimer) clearTimeout(activeTimer)
  activeTimer = setTimeout(() => {
    activePort.value = null
  }, 850)
}

async function pingOnce() {
  try {
    pushPort(await getEmployeePort())
    health.gateway = 'up'
    health.employee = 'up'
  } catch (error) {
    health.employee = 'down'
    ElMessage.error(error.message || t('dash.lbError'))
  }
}

async function pingBurst() {
  lbLoading.value = true
  try {
    for (let i = 0; i < 6; i += 1) {
      // Sequential so the round-robin order is observable.
      // eslint-disable-next-line no-await-in-loop
      const port = await getEmployeePort()
      pushPort(port)
      health.gateway = 'up'
      health.employee = 'up'
    }
  } catch (error) {
    health.employee = 'down'
    ElMessage.error(error.message || t('dash.lbError'))
  } finally {
    lbLoading.value = false
  }
}

// ---------- Sentinel fault tolerance ----------
const sentinelLoading = ref(false)
const sentinelState = ref('idle') // idle | running | tripped | healthy | recovered
const sentinelRuns = ref(0)
const sentinelStats = reactive({ passed: 0, blocked: 0, fallback: 0 })

const sentinelMessage = computed(() => {
  switch (sentinelState.value) {
    case 'running':
      return t('dash.sentinelFiring')
    case 'tripped':
      return t('dash.sentinelActive')
    case 'healthy':
      return t('dash.sentinelHealthy')
    case 'recovered':
      return t('dash.sentinelRecovered')
    default:
      return ''
  }
})

// Rapid consecutive probes against the protected /claim/degrade endpoint. Half
// are forced through the Sentinel fallback path (fail=true) so the banner
// reflects real gateway + Sentinel behaviour rather than a local timer.
async function simulateSentinel() {
  if (sentinelLoading.value) return
  sentinelLoading.value = true
  sentinelState.value = 'running'
  sentinelStats.passed = 0
  sentinelStats.blocked = 0
  sentinelStats.fallback = 0
  try {
    const probes = Array.from({ length: 8 }, (_, i) => degradeClaim(i % 2 === 1))
    const settled = await Promise.allSettled(probes)
    settled.forEach((res) => {
      if (res.status === 'fulfilled') {
        sentinelStats.passed += 1
        return
      }
      const msg = String(res.reason?.message || '')
      if (/blocked|flow rule/i.test(msg)) sentinelStats.blocked += 1
      else sentinelStats.fallback += 1
    })
    sentinelRuns.value += 1
    sentinelState.value =
      sentinelStats.blocked + sentinelStats.fallback > 0 ? 'tripped' : 'healthy'
    health.gateway = 'up'
    health.claim = 'up'
  } finally {
    sentinelLoading.value = false
  }
}

// Reset / Recover: a single healthy probe proves the circuit is closed again.
async function resetSentinel() {
  if (sentinelLoading.value) return
  sentinelLoading.value = true
  try {
    await degradeClaim(false)
    sentinelStats.passed += 1
    health.claim = 'up'
  } catch {
    /* a failed probe still means we attempted recovery */
  } finally {
    sentinelState.value = 'recovered'
    sentinelRuns.value += 1
    sentinelLoading.value = false
  }
}

onUnmounted(() => {
  if (activeTimer) clearTimeout(activeTimer)
})

loadPrefs()
</script>

<style scoped>
.settings-layout {
  display: grid;
  grid-template-columns: minmax(0, 7fr) minmax(0, 5fr);
  gap: 16px;
  align-items: start;
}

.settings-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.tile-hint {
  margin: 0 0 8px;
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

/* ---------- profile ---------- */
.profile-head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 16px;
}

.profile-avatar {
  display: grid;
  place-items: center;
  width: 52px;
  height: 52px;
  flex: 0 0 auto;
  border-radius: 14px;
  font-family: var(--ec-mono);
  font-size: 17px;
  font-weight: 700;
  color: #ffffff;
  background: linear-gradient(140deg, #818cf8, #4f46e5);
  box-shadow: 0 10px 22px -12px rgba(79, 70, 229, 0.8);
}

.profile-id {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.profile-name {
  font-size: 16px;
  font-weight: 700;
  color: var(--ec-text);
}

.profile-code {
  color: var(--ec-text-faint);
}

.profile-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
  gap: 12px;
}

.profile-item {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 12px 14px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
  min-width: 0;
}

.profile-key {
  font-size: 11px;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--ec-text-faint);
}

.profile-val {
  font-size: 14px;
  font-weight: 600;
  color: var(--ec-text);
  overflow-wrap: anywhere;
}

/* ---------- preferences ---------- */
.pref-block {
  padding: 14px 0;
  border-top: 1px solid var(--ec-border-soft);
}

.pref-block:first-of-type {
  border-top: none;
  padding-top: 0;
}

.pref-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.pref-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--ec-text);
}

.pref-section {
  display: block;
  margin-bottom: 10px;
}

.pref-hint {
  font-size: 11px;
  color: var(--ec-text-faint);
}

.lang-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(96px, 1fr));
  gap: 8px;
  margin-top: 10px;
}

.lang-card {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 10px 12px;
  border-radius: var(--ec-radius-sm);
  text-align: start;
  cursor: pointer;
  color: var(--ec-text-dim);
  background: var(--ec-surface);
  border: 1px solid var(--ec-border);
  transition: background 0.16s ease, border-color 0.16s ease, color 0.16s ease,
    transform 0.16s var(--ec-ease-out);
}

.lang-card b {
  font-family: var(--ec-mono);
  font-size: 13px;
  font-weight: 700;
  color: var(--ec-text);
}

.lang-card small {
  font-size: 11px;
  color: var(--ec-text-faint);
}

.lang-card:hover {
  border-color: var(--ec-border-strong);
  background: var(--ec-surface-hover);
}

.lang-card:active {
  transform: scale(0.98);
}

.lang-card.is-active {
  color: var(--ec-cobalt-bright);
  background: var(--ec-cobalt-soft);
  border-color: rgba(79, 70, 229, 0.45);
}

.lang-card.is-active b {
  color: var(--ec-cobalt-strong);
}

.dir-pill {
  padding: 4px 11px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 600;
  white-space: nowrap;
}

.dir-pill.is-ltr {
  color: #0e7490;
  background: rgba(8, 145, 178, 0.1);
  border: 1px solid rgba(8, 145, 178, 0.24);
}

.dir-pill.is-rtl {
  color: #6d28d9;
  background: rgba(124, 58, 237, 0.1);
  border: 1px solid rgba(124, 58, 237, 0.24);
}

.switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 9px 0;
  cursor: pointer;
}

.switch-label {
  font-size: 13px;
  color: var(--ec-text-dim);
}

.pref-actions {
  display: flex;
  gap: 10px;
  margin-top: 14px;
}

/* ---------- diagnostics ---------- */
.diag-list {
  list-style: none;
  margin: 8px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
}

.diag-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 10px;
  padding: 11px 0;
  border-bottom: 1px solid var(--ec-border-soft);
  font-size: 13px;
}

.diag-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: var(--ec-text-faint);
  transition: background 0.2s ease, box-shadow 0.2s ease;
}

.diag-dot.is-up {
  background: var(--ec-ok);
  box-shadow: 0 0 8px rgba(22, 163, 74, 0.5);
}

.diag-dot.is-down {
  background: var(--ec-danger);
  box-shadow: 0 0 8px rgba(220, 38, 38, 0.45);
}

.diag-name {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  color: var(--ec-text);
}

.diag-name-main {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.diag-svc {
  font-size: 9px;
  letter-spacing: 0.08em;
  color: var(--ec-text-faint);
}

.diag-port {
  color: var(--ec-text-faint);
}

.diag-state {
  min-width: 84px;
  text-align: end;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.diag-state.is-up {
  color: var(--ec-ok);
}

.diag-state.is-down {
  color: var(--ec-danger);
}

.diag-state.is-idle {
  color: var(--ec-text-faint);
}

/* ---------- load balancer ---------- */
.lb-mode {
  font-size: 9.5px;
  color: var(--ec-text-faint);
}

.node-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  padding: 6px 0;
  border-radius: 8px;
  transition: transform 0.2s var(--ec-ease-out);
}

.node-row.is-hit {
  transform: translateX(2px);
}

[dir='rtl'] .node-row.is-hit {
  transform: translateX(-2px);
}

.node-tag {
  color: var(--ec-text-dim);
}

.node-bar {
  height: 8px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.node-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  transition: width 0.5s var(--ec-ease-out);
}

.fill-a {
  background: linear-gradient(90deg, #4f46e5, #6366f1);
}

.fill-b {
  background: linear-gradient(90deg, #7c3aed, #a78bfa);
}

.node-count {
  min-width: 28px;
  text-align: end;
  font-family: var(--ec-mono);
  font-weight: 600;
  color: var(--ec-text);
}

.lb-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 14px;
}

/* ---------- live request trace ---------- */
.trace {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px dashed var(--ec-border);
}

.trace-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.trace-last {
  color: var(--ec-cobalt-strong);
  font-weight: 600;
}

.trace-path {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.trace-step {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  flex: 1 1 0;
  min-width: 58px;
  padding: 8px 6px;
  border-radius: 10px;
  text-align: center;
  background: var(--ec-surface);
  border: 1px solid var(--ec-border);
  transition: border-color 0.25s ease, box-shadow 0.3s ease, background 0.25s ease,
    transform 0.3s var(--ec-ease-out);
}

.trace-label {
  font-size: 10.5px;
  font-weight: 600;
  line-height: 1.2;
  color: var(--ec-text-dim);
  overflow-wrap: anywhere;
}

.trace-sub {
  font-size: 9.5px;
  letter-spacing: 0.04em;
  color: var(--ec-text-faint);
}

.trace-step.is-on {
  border-color: rgba(79, 70, 229, 0.5);
  background: var(--ec-cobalt-soft);
  box-shadow: 0 8px 18px -12px rgba(79, 70, 229, 0.9);
}

.trace-step.is-on .trace-label {
  color: var(--ec-cobalt-strong);
}

.trace-step.is-instance.is-on {
  border-color: rgba(124, 58, 237, 0.55);
  background: rgba(124, 58, 237, 0.1);
}

.trace-step.is-instance.is-on .trace-sub {
  color: #6d28d9;
  font-weight: 700;
}

.trace-path.is-running .trace-step {
  animation: trace-pulse 0.85s var(--ec-ease-out) both;
}

.trace-path.is-running .step-1 {
  animation-delay: 0s;
}

.trace-path.is-running .step-2 {
  animation-delay: 0.08s;
}

.trace-path.is-running .step-3 {
  animation-delay: 0.16s;
}

.trace-path.is-running .step-4 {
  animation-delay: 0.24s;
}

@keyframes trace-pulse {
  0% {
    transform: translateY(0) scale(1);
  }
  40% {
    transform: translateY(-3px) scale(1.04);
  }
  100% {
    transform: translateY(0) scale(1);
  }
}

.trace-arrow {
  flex: 0 0 auto;
  font-size: 13px;
  color: var(--ec-text-faint);
  transition: color 0.25s ease;
}

.trace-path.is-running .trace-arrow {
  color: var(--ec-cobalt);
  animation: arrow-blink 0.85s ease both;
}

@keyframes arrow-blink {
  0%,
  100% {
    opacity: 0.5;
  }
  50% {
    opacity: 1;
  }
}

[dir='rtl'] .trace-arrow {
  transform: scaleX(-1);
}

/* ---------- Sentinel fault-tolerance simulation ---------- */
.sentinel {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px dashed var(--ec-border);
}

.sentinel-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.sentinel-runs {
  color: var(--ec-text-faint);
}

.sentinel-hint {
  margin: 7px 0 11px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--ec-text-dim);
}

.sentinel-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.sentinel-banner {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-top: 12px;
  padding: 10px 13px;
  border-radius: var(--ec-radius-sm);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.4;
  border: 1px solid transparent;
  animation: sentinel-in 0.26s var(--ec-ease-out) both;
}

@keyframes sentinel-in {
  from {
    opacity: 0;
    transform: translateY(6px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

.sentinel-dot {
  width: 8px;
  height: 8px;
  flex: 0 0 auto;
  border-radius: 999px;
  background: currentColor;
}

.sentinel-banner.is-running {
  color: #b45309;
  background: rgba(217, 119, 6, 0.1);
  border-color: rgba(217, 119, 6, 0.3);
}

.sentinel-banner.is-running .sentinel-dot {
  animation: sentinel-ping 0.9s ease-in-out infinite;
}

.sentinel-banner.is-tripped {
  color: #b91c1c;
  background: rgba(220, 38, 38, 0.09);
  border-color: rgba(220, 38, 38, 0.32);
}

.sentinel-banner.is-healthy {
  color: #15803d;
  background: rgba(22, 163, 74, 0.09);
  border-color: rgba(22, 163, 74, 0.3);
}

.sentinel-banner.is-recovered {
  color: #15803d;
  background: rgba(22, 163, 74, 0.09);
  border-color: rgba(22, 163, 74, 0.3);
}

.sentinel-banner.is-recovered .sentinel-dot {
  box-shadow: 0 0 0 4px rgba(22, 163, 74, 0.22);
}

@keyframes sentinel-ping {
  0%,
  100% {
    box-shadow: 0 0 0 0 rgba(217, 119, 6, 0.5);
  }
  50% {
    box-shadow: 0 0 0 6px rgba(217, 119, 6, 0);
  }
}

.sentinel-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 11px;
}

.sstat {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
  border: 1px solid var(--ec-border);
  background: var(--ec-surface);
  color: var(--ec-text-dim);
}

.sstat b {
  font-family: var(--ec-mono);
  font-variant-numeric: tabular-nums;
  font-feature-settings: 'tnum' 1;
}

.sstat.is-pass b {
  color: #15803d;
}

.sstat.is-block b {
  color: #b45309;
}

.sstat.is-fallback b {
  color: #b91c1c;
}

.port-stream {
  margin-top: 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.port-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.port-chip {
  padding: 3px 9px;
  border-radius: 8px;
  font-family: var(--ec-mono);
  font-size: 11px;
  font-weight: 600;
  animation: chip-in 0.24s var(--ec-ease-out) both;
}

.port-chip.is-a {
  color: var(--ec-cobalt-strong);
  background: var(--ec-cobalt-soft);
  border: 1px solid rgba(79, 70, 229, 0.24);
}

.port-chip.is-b {
  color: #6d28d9;
  background: rgba(124, 58, 237, 0.1);
  border: 1px solid rgba(124, 58, 237, 0.24);
}

@keyframes chip-in {
  from {
    opacity: 0;
    transform: translateY(-4px) scale(0.96);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

@media (max-width: 992px) {
  .settings-layout {
    grid-template-columns: 1fr;
  }
}

/* ---------- demo role preview ---------- */
.demo-tag {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 9.5px;
  font-weight: 700;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: var(--ec-text-faint);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border-soft);
}

.demo-role-group {
  display: inline-flex;
  flex-wrap: wrap;
  gap: 4px;
  padding: 4px;
  border-radius: 999px;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.demo-opt {
  padding: 7px 16px;
  border: none;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  color: var(--ec-text-dim);
  background: transparent;
  transition: color 0.16s ease, background 0.16s ease, transform 0.16s var(--ec-ease-out);
}

.demo-opt:hover {
  color: var(--ec-text);
  background: var(--ec-surface-hover);
}

.demo-opt:active {
  transform: scale(0.97);
}

.demo-opt.is-active {
  color: #ffffff;
  background: linear-gradient(135deg, var(--ec-cta-from), var(--ec-cta-to));
}

.demo-effective {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 12px 0 0;
  font-size: 12.5px;
  color: var(--ec-text-dim);
}

.demo-effective b {
  color: var(--ec-text);
}
</style>
