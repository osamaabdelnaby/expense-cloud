<template>
  <div class="page">
    <!-- ---------- greeting header ---------- -->
    <header v-reveal class="dash-head">
      <div class="greet">
        <h1 class="greet-title">{{ greeting }}, {{ firstName }}</h1>
        <p class="greet-sub">{{ t('dash.greetSub') }}</p>
      </div>

      <div class="head-tools">
        <el-select v-model="quarter" size="default" class="tool-select" :aria-label="t('dash.quarter')">
          <el-option :label="quarter || t('dash.quarter')" :value="quarter" />
        </el-select>

        <button
          class="notify"
          type="button"
          :title="t('dash.notifications')"
          :aria-label="t('dash.notifications')"
          @click="goClaims"
        >
          <span class="notify-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
              <path d="M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
              <path d="M13.7 21a2 2 0 0 1-3.4 0" />
            </svg>
          </span>
          <span v-if="pendingCount" class="notify-badge tnum">{{ pendingCount }}</span>
        </button>

        <el-button type="primary" class="cta" @click="goNewClaim">
          {{ t('dash.ctaSubmit') }}
        </el-button>
      </div>
    </header>

    <el-alert
      v-if="!employee"
      type="warning"
      :title="t('dash.noEmployee')"
      :closable="false"
      show-icon
      class="mb"
    />

    <!-- ---------- role-scoped workspace panel ---------- -->
    <section v-reveal class="role-panel tile no-lift">
      <div class="role-panel-head">
        <span class="role-chip" :class="isManager ? 'is-manager' : 'is-staff'">{{ roleLabel }}</span>
        <div class="role-panel-copy">
          <h2 class="role-panel-title">
            {{ isManager ? t('role.managerTitle') : t('role.staffTitle') }}
          </h2>
          <p class="role-panel-sub">
            {{ isManager ? t('role.managerHint') : t('role.staffHint') }}
          </p>
        </div>
      </div>

      <div class="role-stats">
        <template v-if="isManager">
          <div class="role-stat">
            <span class="role-stat-label mono-label">{{ t('role.pendingApprovals') }}</span>
            <b class="role-stat-value tnum">{{ pendingCount }}</b>
          </div>
          <div class="role-stat">
            <span class="role-stat-label mono-label">{{ t('role.deptRemaining') }}</span>
            <b class="role-stat-value tnum">{{ formatMoney(remainingDisplay) }}</b>
          </div>
          <div class="role-stat">
            <span class="role-stat-label mono-label">{{ t('role.utilization') }}</span>
            <b class="role-stat-value tnum">{{ targetPercent }}%</b>
          </div>
        </template>
        <template v-else>
          <div class="role-stat">
            <span class="role-stat-label mono-label">{{ t('role.myAllowance') }}</span>
            <b class="role-stat-value tnum">{{ formatMoney(limitDisplay) }}</b>
          </div>
          <div class="role-stat">
            <span class="role-stat-label mono-label">{{ t('role.myClaimsCount') }}</span>
            <b class="role-stat-value tnum">{{ myClaimsCount }}</b>
          </div>
          <div class="role-stat">
            <span class="role-stat-label mono-label">{{ t('role.myPending') }}</span>
            <b class="role-stat-value tnum">{{ pendingCount }}</b>
          </div>
          <div class="role-stat">
            <span class="role-stat-label mono-label">{{ t('role.myApprovedTotal') }}</span>
            <b class="role-stat-value tnum">{{ formatMoney(myApprovedTotal) }}</b>
          </div>
        </template>
      </div>

      <div class="role-actions">
        <el-button type="primary" @click="goNewClaim">{{ t('dash.ctaSubmit') }}</el-button>
        <template v-if="isManager">
          <el-button plain @click="goApprovals">{{ t('role.reviewApprovals') }}</el-button>
          <el-button plain @click="goBudget">{{ t('role.openBudget') }}</el-button>
        </template>
      </div>
    </section>

    <!-- ---------- top KPI strip ---------- -->
    <section class="kpi-strip">
      <article
        v-for="card in kpis"
        :key="card.key"
        v-reveal="{ delay: card.delay }"
        class="tile kpi-card"
        :class="`accent-${card.accent}`"
      >
        <span class="card-arrow corner" aria-hidden="true">↗</span>
        <span class="kpi-label mono-label">{{ card.label }}</span>
        <b class="kpi-value tnum">{{ card.value }}</b>
        <span class="kpi-foot">{{ card.foot }}</span>
      </article>
    </section>

    <!-- ---------- Spring Cloud governance (six capabilities) ---------- -->
    <section v-reveal class="gov-strip mt" :aria-label="t('dash.govTitle')">
      <div class="gov-head">
        <span class="gov-title">{{ t('dash.govTitle') }}</span>
        <span class="gov-sub">{{ t('dash.govSub') }}</span>
      </div>
      <div class="gov-grid">
        <article
          v-for="cap in capabilities"
          :key="cap.code"
          class="gov-card"
          :class="`gov-${cap.accent}`"
          :title="cap.detail"
        >
          <span class="gov-code mono-label">{{ cap.code }}</span>
          <div class="gov-body">
            <strong>{{ cap.title }}</strong>
            <span class="gov-detail">{{ cap.detail }}</span>
          </div>
        </article>
      </div>
    </section>

    <!-- ---------- middle row: department budget + spending donut ---------- -->
    <section class="bento mt">
      <div v-reveal class="tile dept span-7" v-loading="budgetLoading">
        <span class="card-arrow corner" aria-hidden="true">↗</span>

        <div class="tile-title">
          <span>{{ t('dash.deptBudget') }}</span>
          <span class="dept-sel">
            <el-select v-model="deptSelected" size="small" class="mini-select">
              <el-option
                :label="deptSelected || t('dash.department')"
                :value="deptSelected"
              />
            </el-select>
            <el-select v-model="quarter" size="small" class="mini-select">
              <el-option :label="quarter || t('dash.quarter')" :value="quarter" />
            </el-select>
          </span>
        </div>

        <div class="pct-row">
          <div class="pct-block">
            <b class="pct-value tnum">{{ barPercent }}%</b>
            <span class="pct-label mono-label">{{ t('dash.usedPct') }}</span>
          </div>
          <div class="pct-block is-end">
            <b class="pct-value tnum">{{ availablePercent }}%</b>
            <span class="pct-label mono-label">{{ t('dash.availablePct') }}</span>
          </div>
        </div>

        <div class="bar" role="progressbar" :aria-valuenow="barPercent" aria-valuemin="0" aria-valuemax="100">
          <span class="bar-fill" :class="barClass" :style="{ width: barPercent + '%' }"></span>
        </div>

        <div class="mini-stats">
          <div class="mini">
            <span class="mono-label">{{ t('dash.total') }}</span>
            <b class="tnum">{{ formatMoney(totalDisplay) }}</b>
          </div>
          <div class="mini">
            <span class="mono-label">{{ t('dash.used') }}</span>
            <b class="tnum">{{ formatMoney(usedDisplay) }}</b>
          </div>
          <div class="mini">
            <span class="mono-label">{{ t('dash.remaining') }}</span>
            <b class="tnum">{{ formatMoney(remainingDisplay) }}</b>
          </div>
        </div>

        <div class="cache-row">
          <span class="cache-badge" :class="budgetMeta.cacheMode === 'HIT' ? 'is-hit' : 'is-miss'">
            <span class="cache-dot" aria-hidden="true"></span>
            {{ budgetMeta.cacheMode === 'HIT' ? t('dash.cacheHit') : t('dash.cacheMiss') }}
            <b v-if="budgetMeta.latencyMs != null" class="cache-ms tnum">{{ budgetMeta.latencyMs }} ms</b>
          </span>
          <el-button size="small" round :loading="cacheLoading" @click="refreshCache">
            {{ t('dash.cacheRefresh') }}
          </el-button>
        </div>

        <div class="banner" :class="bannerClass">
          <span class="banner-dot" aria-hidden="true"></span>
          {{ bannerText }}
        </div>
      </div>

      <div v-reveal="{ delay: 90 }" class="tile donut-tile span-5">
        <span class="card-arrow corner" aria-hidden="true">↗</span>
        <h2 class="tile-title">
          <span>{{ t('dash.spendByCategory') }}</span>
          <span class="donut-note">{{ t('dash.spendBasis') }}</span>
        </h2>

        <template v-if="donutSegments.length">
          <div class="donut-wrap">
            <svg class="donut" viewBox="0 0 180 180" aria-hidden="true">
              <circle class="donut-track" cx="90" cy="90" r="70" />
              <circle
                v-for="seg in donutSegments"
                :key="seg.key"
                class="donut-seg"
                cx="90"
                cy="90"
                r="70"
                :stroke="seg.color"
                :stroke-dasharray="seg.dasharray"
                :stroke-dashoffset="seg.dashoffset"
              />
            </svg>
            <div class="donut-center">
              <b class="donut-total tnum">{{ formatMoney(spendTotalDisplay) }}</b>
              <span class="mono-label">{{ t('dash.used') }}</span>
            </div>
          </div>

          <ul class="legend">
            <li v-for="seg in donutSegments" :key="seg.key" class="legend-row">
              <span class="legend-dot" :style="{ background: seg.color }" aria-hidden="true"></span>
              <span class="legend-name">{{ seg.label }}</span>
              <span class="legend-amt tnum">{{ formatMoney(seg.amount) }}</span>
              <span class="legend-pct tnum">{{ seg.pct }}%</span>
            </li>
          </ul>
        </template>

        <div v-else class="donut-empty">{{ t('dash.noSpend') }}</div>
      </div>
    </section>

    <!-- ---------- interactive What-If budget simulator + executive export ---------- -->
    <section v-reveal class="mt">
      <WhatIfSimulator />
    </section>

    <!-- ---------- bottom row: recent claims + platform health ---------- -->
    <section class="bento mt">
      <div v-reveal class="tile recent span-7">
        <div class="tile-title">
          <span>{{ t('dash.recentClaims') }}</span>
          <el-button link type="primary" size="small" @click="goClaims">
            {{ t('dash.viewAll') }}
          </el-button>
        </div>

        <el-table
          class="recent-table"
          :data="recentClaims"
          v-loading="listLoading"
          :empty-text="t('claim.noClaims')"
        >
          <el-table-column :label="t('dash.thClaimId')" min-width="150" class-name="col-nowrap">
            <template #default="{ row }">
              <span class="tnum">{{ row.claimNo }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('dash.thCategory')" min-width="118" class-name="col-nowrap">
            <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
          </el-table-column>
          <el-table-column :label="t('dash.thSubmitted')" min-width="128" class-name="col-nowrap">
            <template #default="{ row }">
              <span class="tnum">{{ formatWhen(row.createdAt) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('dash.thAmount')" min-width="118" class-name="col-amount">
            <template #default="{ row }">
              <span class="amount-cell tnum">{{ formatMoney(row.amount) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('dash.thStatus')" min-width="140" class-name="col-nowrap">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)" size="small" round class="status-tag">
                <span class="status-dot" aria-hidden="true"></span>
                {{ statusLabel(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div v-reveal="{ delay: 90 }" class="tile health span-5">
        <span class="card-arrow corner" aria-hidden="true">↗</span>
        <h2 class="tile-title">{{ t('dash.platformHealth') }}</h2>

        <ul class="health-list">
          <li v-for="row in healthRows" :key="row.key" class="health-row" :title="row.svc">
            <span class="health-dot" :class="`is-${row.state}`" aria-hidden="true"></span>
            <span class="health-name">
              <span class="health-name-main">{{ row.label }}</span>
              <small class="health-svc mono-label">{{ row.svc }}</small>
            </span>
            <span class="health-port mono-label tnum">{{ row.port }}</span>
            <span class="health-state" :class="`is-${row.state}`">{{ stateLabel(row.state) }}</span>
          </li>
        </ul>

        <div class="lb-block">
          <div class="lb-head">
            <span class="mono-label">{{ t('dash.lbMode') }}</span>
            <span class="lb-mode">{{ t('dash.lbBalanced') }}</span>
          </div>

          <div class="node-row" :class="{ 'is-hit': activePort === 8071 }">
            <span class="node-tag mono-label tnum">:8071</span>
            <div class="node-bar"><span class="node-fill fill-a" :style="{ width: splitA + '%' }"></span></div>
            <b class="node-count tnum">{{ fmtInt(hit8071Display) }}</b>
          </div>

          <div class="node-row" :class="{ 'is-hit': activePort === 8072 }">
            <span class="node-tag mono-label tnum">:8072</span>
            <div class="node-bar"><span class="node-fill fill-b" :style="{ width: splitB + '%' }"></span></div>
            <b class="node-count tnum">{{ fmtInt(hit8072Display) }}</b>
          </div>

          <p class="lb-hint">{{ t('dash.pingHint') }}</p>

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
    </section>

  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getEmployeePort } from '../api/employee'
import { degradeClaim } from '../api/claim'
import { getEmployee } from '../utils/session'
import { isManager } from '../utils/role'
import {
  budgetMeta,
  budgetState,
  claimsState,
  invalidateBudget,
  loadBudget as storeLoadBudget,
  loadClaims as storeLoadClaims,
  onExternalDataChange
} from '../utils/cloudStore'
import { useCountUp } from '../utils/useCountUp'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'
import WhatIfSimulator from '../components/WhatIfSimulator.vue'

const router = useRouter()
const employee = getEmployee()
const budgetLoading = ref(false)
const listLoading = ref(false)
const lbLoading = ref(false)

// Shared reactive store so a claim submitted / cancelled on another route or
// browser tab is reflected here without a manual reload.
const budget = budgetState

// Selector state — populated from the live budget/employee payload (the backend
// exposes one department + one quarter per employee, so each list has one option).
const quarter = ref('')
const deptSelected = ref(employee?.departmentName || '')

// Smoothed readouts for the balance KPIs (tabular-nums keeps them jitter-free).
const totalDisplay = useCountUp(() => budget.totalBudget)
const usedDisplay = useCountUp(() => budget.usedBudget, { delay: 70 })
const remainingDisplay = useCountUp(() => budget.remainingBudget, { delay: 140 })
const limitDisplay = useCountUp(() => employee?.singleLimit)

// ---------- claims ----------
const claims = computed(() => claimsState.list)

const pendingCount = computed(
  () => claims.value.filter((c) => c.status === 'PENDING' || c.status === 'PENDING_REVIEW').length
)

// Newest first, capped at five rows for the "Recent claims" panel.
const recentClaims = computed(() => {
  const list = [...claims.value]
  list.sort((a, b) => new Date(b.createdAt || 0) - new Date(a.createdAt || 0))
  return list.slice(0, 5)
})

// ---------- greeting ----------
const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 12) return t('dash.greetMorning')
  if (hour < 18) return t('dash.greetAfternoon')
  return t('dash.greetEvening')
})

const firstName = computed(() => {
  const name = (employee?.empName || '').trim()
  if (name) return name.split(/\s+/)[0]
  return employee?.empCode || ''
})

const roleLabel = computed(() =>
  isManager.value ? t('app.roleManager') : t('app.roleStaff')
)

// ---------- KPI strip ----------
// Staff lead with their personal single-claim allowance; managers lead with the
// department balance they govern. Delay is re-derived so the reveal still
// staggers left-to-right after the role reorder.
const kpis = computed(() => {
  const cards = [
    {
      key: 'remaining',
      label: t('dash.kpiRemaining'),
      value: formatMoney(remainingDisplay.value),
      foot: budget.departmentName || '—',
      accent: 'blue'
    },
    {
      key: 'allocation',
      label: t('dash.kpiAllocation'),
      value: formatMoney(totalDisplay.value),
      foot: quarter.value || '—',
      accent: 'blue'
    },
    {
      key: 'spent',
      label: t('dash.kpiSpent'),
      value: formatMoney(usedDisplay.value),
      foot: `${targetPercent.value}% ${t('dash.usedPct')}`,
      accent: 'green'
    },
    {
      key: 'limit',
      label: t('dash.kpiLimit'),
      value: formatMoney(limitDisplay.value),
      foot: roleLabel.value,
      accent: 'green'
    }
  ]
  const ordered = isManager.value ? cards : [cards[3], cards[0], cards[1], cards[2]]
  return ordered.map((card, index) => ({ ...card, delay: index * 60 }))
})

// ---------- department budget bar ----------
const targetPercent = computed(() => {
  const total = Number(budget.totalBudget) || 0
  if (!total) return 0
  return Math.min(100, Math.round((Number(budget.usedBudget) / total) * 100))
})

// Sweeps 0 → target on every load/update so the fill is always visibly animated.
const barPercent = ref(0)
const availablePercent = computed(() => Math.max(0, 100 - barPercent.value))

function animateBar() {
  barPercent.value = 0
  requestAnimationFrame(() => {
    requestAnimationFrame(() => {
      barPercent.value = targetPercent.value
    })
  })
}

const barClass = computed(() => {
  if (targetPercent.value >= 100) return 'is-over'
  if (targetPercent.value >= 80) return 'is-watch'
  return 'is-ok'
})

const bannerText = computed(() => {
  if (targetPercent.value >= 100) return t('dash.bannerOver')
  if (targetPercent.value >= 80) return t('dash.bannerWatch')
  return t('dash.bannerOk')
})

const bannerClass = computed(() => barClass.value)

// ---------- spending by category (donut) ----------
const CATEGORY_ORDER = ['TRAVEL', 'HOTEL', 'CLIENT_MEAL', 'EQUIPMENT']
const CAT_COLORS = {
  TRAVEL: '#4f46e5',
  HOTEL: '#7c3aed',
  CLIENT_MEAL: '#0ea5e9',
  EQUIPMENT: '#f59e0b'
}
// Only amounts that actually reserve budget count toward "spending".
const SPEND_STATUSES = ['APPROVED', 'PENDING', 'PENDING_REVIEW']

const CAT_LABEL_KEYS = {
  TRAVEL: 'dash.catTravel',
  HOTEL: 'dash.catHotel',
  CLIENT_MEAL: 'dash.catMeal',
  EQUIPMENT: 'dash.catEquipment'
}

function categoryLabel(code) {
  const key = CAT_LABEL_KEYS[code]
  return key ? t(key) : code
}

const spendByCategory = computed(() => {
  // Step 1 — category weights from the employee's *active* claims (both APPROVED
  // and PENDING_REVIEW reserve budget). This gives the mix, not the total.
  const weights = { TRAVEL: 0, HOTEL: 0, CLIENT_MEAL: 0, EQUIPMENT: 0 }
  claims.value.forEach((claim) => {
    if (SPEND_STATUSES.includes(claim.status)) {
      weights[claim.category] = (weights[claim.category] || 0) + Number(claim.amount || 0)
    }
  })
  const weightTotal = Object.values(weights).reduce((sum, value) => sum + value, 0)

  // Step 2 — reconcile onto the department's authoritative spent figure
  // (`budget.usedBudget`, identical to the KPI card + budget summary) so the
  // donut total, centre label, category items and percentages all agree.
  const base = Number(budget.usedBudget) || 0
  const map = { TRAVEL: 0, HOTEL: 0, CLIENT_MEAL: 0, EQUIPMENT: 0 }
  if (weightTotal > 0 && base > 0) {
    CATEGORY_ORDER.forEach((code) => {
      map[code] = (weights[code] / weightTotal) * base
    })
  }
  return map
})

const spendTotal = computed(() =>
  Object.values(spendByCategory.value).reduce((sum, value) => sum + value, 0)
)
const spendTotalDisplay = useCountUp(() => spendTotal.value, { delay: 120 })

const DONUT_R = 70
const DONUT_C = 2 * Math.PI * DONUT_R

// Segments grow from 0 → their share on mount via a stroke-dasharray transition.
const donutReady = ref(false)

const donutSegments = computed(() => {
  const entries = CATEGORY_ORDER.map((code) => ({
    code,
    label: categoryLabel(code),
    color: CAT_COLORS[code],
    amount: spendByCategory.value[code] || 0
  })).filter((entry) => entry.amount > 0)

  const total = entries.reduce((sum, entry) => sum + entry.amount, 0) || 1
  let acc = 0

  const segments = entries.map((entry) => {
    const share = entry.amount / total
    const len = share * DONUT_C * (donutReady.value ? 1 : 0)
    const segment = {
      key: entry.code,
      label: entry.label,
      color: entry.color,
      amount: entry.amount,
      rawPct: share * 100,
      dasharray: `${len} ${DONUT_C - len}`,
      dashoffset: -acc
    }
    acc += share * DONUT_C
    return segment
  })

  // Largest-remainder rounding keeps the visible percentage badges summing to
  // exactly 100% (no 99% / 101% drift from independent rounding).
  const pcts = segments.map((seg) => Math.floor(seg.rawPct))
  let remainder = 100 - pcts.reduce((sum, value) => sum + value, 0)
  segments
    .map((seg, index) => ({ index, frac: seg.rawPct - Math.floor(seg.rawPct) }))
    .sort((a, b) => b.frac - a.frac)
    .forEach(({ index }) => {
      if (remainder > 0) {
        pcts[index] += 1
        remainder -= 1
      }
    })

  return segments.map((seg, index) => ({ ...seg, pct: pcts[index] }))
})

// ---------- platform health ----------
const health = reactive({
  gateway: 'idle',
  employee: 'idle',
  budget: 'idle',
  claim: 'idle'
})

const healthRows = computed(() => [
  { key: 'gateway', label: t('dash.svcGateway'), svc: 'api-gateway', port: '7000', state: health.gateway },
  {
    key: 'employee',
    label: t('dash.svcEmployee'),
    svc: 'service-employee',
    port: '8071/8072',
    state: health.employee
  },
  { key: 'budget', label: t('dash.svcBudget'), svc: 'service-budget', port: '8081', state: health.budget },
  { key: 'claim', label: t('dash.svcClaim'), svc: 'service-claim', port: '8091', state: health.claim }
])

// The six Spring Cloud governance capabilities, surfaced as a compact demo
// strip. Titles/details are reactive so they follow the active language.
const capabilities = computed(() => [
  { code: 'NACOS', accent: 'indigo', title: t('dash.govDiscovery'), detail: t('dash.govDiscoveryDetail') },
  { code: 'GATEWAY', accent: 'indigo', title: t('dash.govGateway'), detail: t('dash.govGatewayDetail') },
  { code: 'LB', accent: 'violet', title: t('dash.govLb'), detail: t('dash.govLbDetail') },
  { code: 'SENTINEL', accent: 'amber', title: t('dash.govFault'), detail: t('dash.govFaultDetail') },
  { code: 'REDIS', accent: 'cyan', title: t('dash.govCache'), detail: t('dash.govCacheDetail') },
  { code: 'CONFIG', accent: 'green', title: t('dash.govConfig'), detail: t('dash.govConfigDetail') }
])

function stateLabel(state) {
  if (state === 'up') return t('dash.stUp')
  if (state === 'down') return t('dash.stDown')
  return t('dash.stIdle')
}

// ---------- load-balancer traffic ----------
const portHistory = ref([])
const activePort = ref(null)
// Port that served the most recent request, surfaced by the request-trace path.
const lastPort = ref(null)
const traceActive = computed(() => activePort.value !== null)
let activeTimer = null

const hit8071 = computed(() => portHistory.value.filter((entry) => entry.port === 8071).length)
const hit8072 = computed(() => portHistory.value.filter((entry) => entry.port === 8072).length)
const hit8071Display = useCountUp(() => hit8071.value)
const hit8072Display = useCountUp(() => hit8072.value)

const totalHits = computed(() => hit8071.value + hit8072.value)
const splitA = computed(() => (totalHits.value ? (hit8071.value / totalHits.value) * 100 : 50))
const splitB = computed(() => (totalHits.value ? (hit8072.value / totalHits.value) * 100 : 50))

// ---------- helpers ----------
function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

function fmtInt(value) {
  return Math.round(Number(value) || 0)
}

function formatWhen(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '—'
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function statusType(status) {
  switch (status) {
    case 'APPROVED':
      return 'success'
    case 'PENDING_REVIEW':
    case 'PENDING':
      return 'warning'
    case 'REJECTED':
      return 'danger'
    case 'CANCELLED':
      return 'info'
    default:
      return 'info'
  }
}

function statusLabel(status) {
  switch (status) {
    case 'APPROVED':
      return t('claim.statusApproved')
    case 'PENDING_REVIEW':
    case 'PENDING':
      return t('claim.statusPending')
    case 'REJECTED':
      return t('claim.statusRejected')
    case 'CANCELLED':
      return t('claim.statusCancelled')
    default:
      return status
  }
}

function goClaims() {
  router.push('/claims')
}

// ---------- role-scoped shortcuts & stats ----------
function goNewClaim() {
  router.push('/claims/new')
}

function goApprovals() {
  router.push('/workflows')
}

function goBudget() {
  router.push('/budget')
}

// Personal counters for the Staff workspace (all read the shared ledger).
const myClaimsCount = computed(() => claims.value.length)
const myApprovedTotal = computed(() =>
  claims.value
    .filter((claim) => claim.status === 'APPROVED')
    .reduce((sum, claim) => sum + Number(claim.amount || 0), 0)
)

// ---------- data loading (through the shared store) ----------
const cacheLoading = ref(false)

async function loadBudget({ evict = false } = {}) {
  if (!employee?.departmentId) return
  budgetLoading.value = true
  try {
    const data = await storeLoadBudget({ evict })
    if (!data) return
    quarter.value = data.fiscalQuarter || ''
    deptSelected.value = data.departmentName || deptSelected.value
    animateBar()
    health.gateway = 'up'
    health.budget = 'up'
  } catch (error) {
    health.budget = 'down'
    health.gateway = 'down'
    ElMessage.error(error.message || t('dash.loadError'))
  } finally {
    budgetLoading.value = false
  }
}

async function loadClaims() {
  if (!employee?.id) return
  listLoading.value = true
  try {
    await storeLoadClaims()
    health.gateway = 'up'
    health.claim = 'up'
  } catch {
    claimsState.list = []
    health.claim = 'down'
  } finally {
    listLoading.value = false
  }
}

// "Refresh / Evict Cache": mimic the @CacheEvict of a mutation, force the next
// read back through the database (→ MISS) and repopulate Redis.
async function refreshCache() {
  if (cacheLoading.value) return
  cacheLoading.value = true
  try {
    invalidateBudget()
    await loadBudget({ evict: true })
    ElMessage.success(t('dash.cacheEvicted'))
  } finally {
    cacheLoading.value = false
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
// are forced through the Sentinel fallback path (fail=true), the rest exercise
// the healthy path — so the banner reflects real gateway + Sentinel behaviour.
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

function pushPort(port) {
  // A monotonic id keeps every chip a stable list item that animates on insert.
  portHistory.value = [{ id: Date.now() + Math.random(), port }, ...portHistory.value].slice(0, 12)
  lastPort.value = port

  // Flash the node that just received traffic.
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
      // Sequential calls so the round-robin order is easy to observe.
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

let stopExternal = null

onMounted(() => {
  loadBudget()
  loadClaims()
  // Let the donut segments paint at zero, then transition to their real share.
  requestAnimationFrame(() => {
    requestAnimationFrame(() => {
      donutReady.value = true
    })
  })
  // Keep this view live when a claim is submitted / cancelled in a sibling tab.
  stopExternal = onExternalDataChange(() => {
    loadBudget()
    loadClaims()
  })
})

onUnmounted(() => {
  if (activeTimer) clearTimeout(activeTimer)
  if (stopExternal) stopExternal()
})
</script>

<style scoped>
.mb {
  margin-bottom: 16px;
}

.mt {
  margin-top: 16px;
}

/* ---------- greeting header ---------- */
.dash-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  flex-wrap: wrap;
  margin-bottom: 22px;
}

.greet-title {
  margin: 0;
  font-size: 27px;
  font-weight: 700;
  letter-spacing: -0.025em;
  color: var(--ec-text);
}

.greet-sub {
  margin: 7px 0 0;
  font-size: 13px;
  color: var(--ec-text-dim);
}

.head-tools {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.tool-select {
  width: 132px;
}

.notify {
  position: relative;
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: 12px;
  cursor: pointer;
  color: var(--ec-text-dim);
  background: var(--ec-surface);
  border: 1px solid var(--ec-border);
  transition: color 0.16s ease, border-color 0.16s ease, background 0.16s ease,
    transform 0.16s var(--ec-ease-out);
}

.notify:hover {
  color: var(--ec-cobalt);
  border-color: var(--ec-border-strong);
  background: var(--ec-surface-hover);
}

.notify:active {
  transform: scale(0.97);
}

.notify-badge {
  position: absolute;
  top: -6px;
  inset-inline-end: -6px;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  font-family: var(--ec-mono);
  font-size: 10.5px;
  font-weight: 700;
  line-height: 18px;
  text-align: center;
  color: #ffffff;
  background: var(--ec-cobalt);
  box-shadow: 0 0 0 2px var(--ec-bg);
}

.cta {
  font-weight: 600;
}

/* ---------- role-scoped workspace panel ---------- */
.role-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-bottom: 16px;
}

.role-panel-head {
  display: flex;
  align-items: flex-start;
  gap: 14px;
}

.role-chip {
  flex: 0 0 auto;
  padding: 5px 12px;
  border-radius: 999px;
  font-family: var(--ec-mono);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: var(--ec-cobalt-bright);
  background: var(--ec-cobalt-soft);
  border: 1px solid rgba(79, 70, 229, 0.3);
}

.role-chip.is-manager {
  color: #6d28d9;
  background: rgba(124, 58, 237, 0.12);
  border-color: rgba(124, 58, 237, 0.32);
}

.role-panel-copy {
  min-width: 0;
}

.role-panel-title {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: -0.015em;
  color: var(--ec-text);
}

.role-panel-sub {
  margin: 5px 0 0;
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--ec-text-dim);
}

.role-stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
  gap: 12px;
}

.role-stat {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 12px 14px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.role-stat-label {
  color: var(--ec-text-faint);
}

.role-stat-value {
  font-family: var(--ec-mono);
  font-size: 20px;
  font-weight: 600;
  letter-spacing: -0.02em;
  color: var(--ec-text);
}

.role-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

/* ---------- KPI strip ---------- */
.kpi-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.kpi-card {
  display: flex;
  flex-direction: column;
  gap: 9px;
  min-width: 0;
}

/* soft pastel corner wash on the top KPI row — periwinkle on the left cards,
   mint on the right cards; painted as the card background so text stays crisp */
.kpi-card.accent-blue {
  background-image:
    radial-gradient(132% 98% at -6% 122%, rgba(99, 102, 241, 0.22), transparent 60%),
    radial-gradient(96% 78% at 26% 134%, rgba(129, 140, 248, 0.16), transparent 62%);
  background-repeat: no-repeat;
}

.kpi-card.accent-green {
  background-image:
    radial-gradient(132% 98% at 106% 122%, rgba(16, 185, 129, 0.2), transparent 60%),
    radial-gradient(96% 78% at 74% 134%, rgba(52, 211, 153, 0.15), transparent 62%);
  background-repeat: no-repeat;
}

.kpi-label {
  color: var(--ec-text-faint);
}

.kpi-value {
  font-family: var(--ec-mono);
  /* fluid so long figures never overflow a narrow KPI card */
  font-size: clamp(19px, 1.5vw + 12px, 25px);
  font-weight: 600;
  line-height: 1.05;
  letter-spacing: -0.02em;
  color: var(--ec-text);
  white-space: nowrap;
}

.kpi-foot {
  font-size: 12px;
  color: var(--ec-text-dim);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ---------- department budget ---------- */
.dept-sel {
  display: inline-flex;
  gap: 8px;
}

.mini-select {
  width: 132px;
}

.pct-row {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 12px;
}

.pct-block {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.pct-block.is-end {
  text-align: end;
  align-items: flex-end;
}

.pct-value {
  font-family: var(--ec-mono);
  font-size: clamp(22px, 1.8vw + 12px, 30px);
  font-weight: 600;
  line-height: 1;
  color: var(--ec-text);
}

.pct-block.is-end .pct-value {
  color: var(--ec-ok);
}

.pct-label {
  color: var(--ec-text-faint);
}

.bar {
  position: relative;
  height: 12px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.bar-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  transition: width 0.7s var(--ec-ease-out);
}

.bar-fill.is-ok {
  background: linear-gradient(90deg, #4f46e5, #6366f1);
}

.bar-fill.is-watch {
  background: linear-gradient(90deg, #d97706, #f59e0b);
}

.bar-fill.is-over {
  background: linear-gradient(90deg, #dc2626, #f87171);
}

.mini-stats {
  display: grid;
  /* auto-fit keeps the three balances on one clean row on desktop and drops to
     two columns (never clipping) as the card narrows on mobile */
  grid-template-columns: repeat(auto-fit, minmax(120px, 1fr));
  gap: 12px;
  margin-top: 16px;
}

.mini {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 12px 14px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-2);
  border: 1px solid var(--ec-border);
  min-width: 0;
}

.mini b {
  font-family: var(--ec-mono);
  /* fluid + no ellipsis: Total / Used / Remaining figures stay whole at every width */
  font-size: clamp(12.5px, 0.5vw + 10.5px, 15px);
  font-weight: 600;
  letter-spacing: -0.01em;
  color: var(--ec-text);
  white-space: nowrap;
}

.banner {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-top: 16px;
  padding: 11px 14px;
  border-radius: var(--ec-radius-sm);
  font-size: 13px;
  font-weight: 600;
}

.banner-dot {
  width: 8px;
  height: 8px;
  flex: 0 0 auto;
  border-radius: 999px;
}

.banner.is-ok {
  color: #15803d;
  background: rgba(22, 163, 74, 0.09);
  border: 1px solid rgba(22, 163, 74, 0.28);
}

.banner.is-ok .banner-dot {
  background: var(--ec-ok);
}

.banner.is-watch {
  color: #b45309;
  background: rgba(217, 119, 6, 0.1);
  border: 1px solid rgba(217, 119, 6, 0.3);
}

.banner.is-watch .banner-dot {
  background: var(--ec-warn);
}

.banner.is-over {
  color: #b91c1c;
  background: rgba(220, 38, 38, 0.09);
  border: 1px solid rgba(220, 38, 38, 0.3);
}

.banner.is-over .banner-dot {
  background: var(--ec-danger);
}

/* ---------- spending donut ---------- */
.donut-tile {
  display: flex;
  flex-direction: column;
}

.donut-note {
  font-family: 'Inter', 'Helvetica Neue', Helvetica, Arial, sans-serif;
  font-size: 10.5px;
  font-weight: 500;
  letter-spacing: 0;
  text-transform: none;
  color: var(--ec-text-faint);
}

.donut-wrap {
  position: relative;
  width: 190px;
  height: 190px;
  margin: 6px auto 18px;
}

.donut {
  width: 100%;
  height: 100%;
  transform: rotate(-90deg);
}

.donut-track {
  fill: none;
  stroke: var(--ec-surface-muted);
  stroke-width: 16;
}

.donut-seg {
  fill: none;
  stroke-width: 16;
  transition: stroke-dasharray 0.8s var(--ec-ease-out);
}

.donut-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  text-align: center;
}

.donut-total {
  font-family: var(--ec-mono);
  font-size: 17px;
  font-weight: 600;
  color: var(--ec-text);
  white-space: nowrap;
}

.legend {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
}

.legend-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 10px;
  padding: 9px 0;
  border-top: 1px solid var(--ec-border-soft);
  font-size: 13px;
}

.legend-row:first-child {
  border-top: none;
}

.legend-dot {
  width: 9px;
  height: 9px;
  border-radius: 3px;
}

.legend-name {
  min-width: 0;
  color: var(--ec-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.legend-amt {
  font-family: var(--ec-mono);
  font-weight: 600;
  color: var(--ec-text);
  white-space: nowrap;
}

.legend-pct {
  min-width: 44px;
  text-align: end;
  font-family: var(--ec-mono);
  font-size: 12px;
  color: var(--ec-text-faint);
  white-space: nowrap;
}

.donut-empty {
  flex: 1 1 auto;
  display: grid;
  place-items: center;
  min-height: 220px;
  font-size: 13px;
  color: var(--ec-text-faint);
  text-align: center;
}

/* ---------- recent claims ---------- */
.recent {
  overflow: hidden;
}

.recent-table {
  width: 100%;
}

.recent-table :deep(.col-nowrap),
.recent-table :deep(.col-nowrap .cell) {
  white-space: nowrap;
}

/* amounts: right-aligned, tabular so digits line up row-to-row */
.recent-table :deep(.col-amount .cell) {
  text-align: end;
}

.amount-cell {
  font-family: var(--ec-mono);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  font-feature-settings: 'tnum' 1;
  white-space: nowrap;
  color: var(--ec-text);
}

/* status badges: a coloured dot inside the tag makes the state unmistakable */
.status-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
}

.status-dot {
  width: 6px;
  height: 6px;
  flex: 0 0 auto;
  border-radius: 999px;
  background: currentColor;
}

/* ---------- platform health ---------- */
.health-list {
  list-style: none;
  margin: 0 0 16px;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.health-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 10px;
  padding: 10px 0;
  border-bottom: 1px solid var(--ec-border-soft);
  font-size: 13px;
}

.health-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: var(--ec-text-faint);
  transition: background 0.2s ease, box-shadow 0.2s ease;
}

.health-dot.is-up {
  background: var(--ec-ok);
  box-shadow: 0 0 8px rgba(22, 163, 74, 0.5);
}

.health-dot.is-down {
  background: var(--ec-danger);
  box-shadow: 0 0 8px rgba(220, 38, 38, 0.45);
}

.health-name {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  color: var(--ec-text);
}

.health-name-main {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.health-svc {
  font-size: 9px;
  letter-spacing: 0.08em;
  color: var(--ec-text-faint);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.health-port {
  color: var(--ec-text-faint);
}

.health-state {
  min-width: 84px;
  text-align: end;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.health-state.is-up {
  color: var(--ec-ok);
}

.health-state.is-down {
  color: var(--ec-danger);
}

.health-state.is-idle {
  color: var(--ec-text-faint);
}

.lb-block {
  margin-top: 4px;
  padding: 14px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.lb-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.lb-mode {
  font-size: 12px;
  color: var(--ec-text-dim);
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
  background: var(--ec-surface);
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
  transition: color 0.2s ease;
}

.node-row.is-hit .node-count {
  color: var(--ec-cobalt);
}

.lb-hint {
  margin: 12px 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--ec-text-dim);
}

.lb-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

/* ---------- Redis cache badge (near the budget summary) ---------- */
.cache-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 14px;
}

.cache-badge {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 11px;
  border-radius: 999px;
  font-family: var(--ec-mono);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.02em;
  white-space: nowrap;
  border: 1px solid transparent;
  transition: background 0.25s ease, border-color 0.25s ease, color 0.25s ease;
}

.cache-badge.is-hit {
  color: #15803d;
  background: rgba(22, 163, 74, 0.1);
  border-color: rgba(22, 163, 74, 0.3);
}

.cache-badge.is-miss {
  color: #0e7490;
  background: rgba(8, 145, 178, 0.1);
  border-color: rgba(8, 145, 178, 0.3);
}

.cache-dot {
  width: 7px;
  height: 7px;
  flex: 0 0 auto;
  border-radius: 999px;
  background: currentColor;
  box-shadow: 0 0 0 3px color-mix(in srgb, currentColor 22%, transparent);
}

.cache-ms {
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  font-feature-settings: 'tnum' 1;
  opacity: 0.85;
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

/* sequential pulse along the path while a request is in flight */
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
  animation: msg-in 0.26s var(--ec-ease-out) both;
}

@keyframes msg-in {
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

/* ---------- Spring Cloud governance strip ---------- */
.gov-strip {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.gov-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
}

.gov-title {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: var(--ec-text);
}

.gov-sub {
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

.gov-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 10px;
}

.gov-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 12px;
  min-height: 104px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface);
  border: 1px solid var(--ec-border);
  box-shadow: var(--ec-shadow);
  transition: border-color 0.18s ease, box-shadow 0.22s ease, transform 0.2s var(--ec-ease-out);
}

.gov-card:hover {
  transform: translateY(-2px);
  border-color: var(--ec-border-strong);
  box-shadow: var(--ec-shadow-lg);
}

.gov-code {
  align-self: flex-start;
  padding: 2px 7px;
  border-radius: 6px;
  font-size: 9.5px;
  letter-spacing: 0.12em;
  color: var(--ec-cobalt-strong);
  background: var(--ec-cobalt-soft);
  border: 1px solid rgba(79, 70, 229, 0.22);
}

.gov-body {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  flex: 1 1 auto;
}

.gov-body strong {
  font-size: 12.5px;
  font-weight: 700;
  line-height: 1.3;
  color: var(--ec-text);
}

.gov-detail {
  display: block;
  font-size: 11px;
  line-height: 1.55;
  color: var(--ec-text-dim);
  overflow-wrap: anywhere;
}

.gov-violet .gov-code {
  color: #6d28d9;
  background: rgba(124, 58, 237, 0.1);
  border-color: rgba(124, 58, 237, 0.24);
}

.gov-amber .gov-code {
  color: #b45309;
  background: rgba(217, 119, 6, 0.1);
  border-color: rgba(217, 119, 6, 0.26);
}

.gov-cyan .gov-code {
  color: #0e7490;
  background: rgba(8, 145, 178, 0.1);
  border-color: rgba(8, 145, 178, 0.24);
}

.gov-green .gov-code {
  color: #15803d;
  background: rgba(22, 163, 74, 0.1);
  border-color: rgba(22, 163, 74, 0.26);
}

/* ---------- responsive ---------- */
@media (max-width: 992px) {
  .kpi-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .gov-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 620px) {
  .kpi-strip {
    grid-template-columns: 1fr;
  }

  .gov-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .head-tools {
    width: 100%;
  }

  .tool-select {
    flex: 1 1 auto;
  }
}
</style>
