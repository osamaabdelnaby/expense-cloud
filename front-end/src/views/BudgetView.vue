<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('budget.title') }}</h1>
        <p class="page-sub">{{ t('budget.subtitle') }}</p>
      </div>
      <el-button size="default" round :loading="loading" @click="refresh">
        {{ t('budget.refresh') }}
      </el-button>
    </div>

    <el-alert
      v-if="!employee"
      type="warning"
      :title="t('claim.noEmployee')"
      :closable="false"
      show-icon
      class="mb"
    />

    <!-- KPI strip -->
    <section class="kpi-strip" v-loading="loading">
      <article v-for="card in kpis" :key="card.key" v-reveal="{ delay: card.delay }" class="tile kpi-card">
        <span class="card-arrow corner" aria-hidden="true">↗</span>
        <span class="kpi-label mono-label">{{ card.label }}</span>
        <b class="kpi-value tnum">{{ card.value }}</b>
        <span class="kpi-foot">{{ card.foot }}</span>
      </article>
    </section>

    <!-- utilization + category breakdown -->
    <section class="bento mt">
      <div v-reveal class="tile span-7">
        <h2 class="tile-title">
          <span>{{ t('budget.utilization') }}</span>
          <span class="head-meta">
            <span class="meta-chip mono-label">{{ budget.departmentName || t('budget.department') }}</span>
            <span class="meta-chip mono-label">{{ budget.fiscalQuarter || t('budget.quarter') }}</span>
            <span class="cache-badge" :class="budgetMeta.cacheMode === 'HIT' ? 'is-hit' : 'is-miss'">
              <span class="cache-dot" aria-hidden="true"></span>
              {{ budgetMeta.cacheMode === 'HIT' ? t('dash.cacheHit') : t('dash.cacheMiss') }}
              <b v-if="budgetMeta.latencyMs != null" class="cache-ms tnum">{{ budgetMeta.latencyMs }} ms</b>
            </span>
            <el-button size="small" round :loading="cacheLoading" @click="refreshCache">
              {{ t('dash.cacheRefresh') }}
            </el-button>
          </span>
        </h2>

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
            <span class="mono-label">{{ t('budget.allocation') }}</span>
            <b class="tnum">{{ formatMoney(totalDisplay) }}</b>
          </div>
          <div class="mini">
            <span class="mono-label">{{ t('budget.spent') }}</span>
            <b class="tnum">{{ formatMoney(usedDisplay) }}</b>
          </div>
          <div class="mini">
            <span class="mono-label">{{ t('budget.remaining') }}</span>
            <b class="tnum">{{ formatMoney(remainingDisplay) }}</b>
          </div>
        </div>

        <div class="banner" :class="bannerClass">
          <span class="banner-dot" aria-hidden="true"></span>
          {{ bannerText }}
        </div>
      </div>

      <div v-reveal="{ delay: 90 }" class="tile span-5">
        <h2 class="tile-title">{{ t('budget.categoryUtilization') }}</h2>

        <ul v-if="categoryRows.length" class="cat-list">
          <li v-for="row in categoryRows" :key="row.code" class="cat-row">
            <div class="cat-head">
              <span class="cat-name">
                <span class="cat-dot" :style="{ background: row.color }" aria-hidden="true"></span>
                {{ row.label }}
              </span>
              <span class="cat-amt tnum">{{ formatMoney(row.amount) }}</span>
            </div>
            <div class="cat-bar">
              <span
                class="cat-fill"
                :style="{ width: row.pct + '%', background: row.color }"
              ></span>
            </div>
            <span class="cat-pct tnum">{{ row.pct }}%</span>
          </li>
        </ul>
        <div v-else class="cat-empty">{{ t('budget.noCategory') }}</div>
      </div>
    </section>

    <!-- policy + cache + config -->
    <section class="bento mt">
      <div v-reveal class="tile span-4">
        <h2 class="tile-title">
          <span>{{ t('budget.policy') }}</span>
          <span class="live-badge">
            <span class="live-dot" aria-hidden="true"></span>{{ t('budget.live') }}
          </span>
        </h2>

        <div class="policy-row">
          <div class="policy-text">
            <span class="policy-name">{{ t('budget.singleLimit') }}</span>
            <span class="policy-hint">{{ t('budget.singleLimitHint') }}</span>
          </div>
          <b class="policy-val tnum">{{ formatMoney(limitValue) }}</b>
        </div>

        <div class="policy-row">
          <div class="policy-text">
            <span class="policy-name">{{ t('budget.autoApprove') }}</span>
            <span class="policy-hint">{{ t('budget.autoApproveHint') }}</span>
          </div>
          <b class="policy-val tnum">{{ formatMoney(autoApprove) }}</b>
        </div>
      </div>

      <div v-reveal="{ delay: 70 }" class="tile span-4">
        <h2 class="tile-title">{{ t('budget.cacheTitle') }}</h2>
        <p class="tile-hint">{{ t('budget.cacheHint') }}</p>

        <div class="gov-row">
          <span class="gov-row-name">{{ t('budget.cacheBudget') }}</span>
          <span class="gov-tag tnum">{{ t('budget.cacheTag') }}</span>
        </div>
        <div class="gov-row">
          <span class="gov-row-name">{{ t('budget.cacheEmployee') }}</span>
          <span class="gov-tag tnum">{{ t('budget.cacheTag') }}</span>
        </div>
        <div class="gov-row">
          <span class="gov-row-name">deduct / refund</span>
          <span class="gov-tag is-evict tnum">{{ t('budget.evictTag') }}</span>
        </div>
      </div>

      <div v-reveal="{ delay: 140 }" class="tile span-4">
        <h2 class="tile-title">{{ t('budget.configTitle') }}</h2>
        <p class="tile-hint">{{ t('budget.configHint') }}</p>

        <div class="gov-row">
          <span class="gov-row-name mono-label">expense.auto-approve-threshold</span>
          <span class="gov-tag is-config tnum">{{ formatMoney(autoApprove) }}</span>
        </div>
        <div class="gov-row">
          <span class="gov-row-name mono-label">@RefreshScope</span>
          <span class="gov-tag is-config">Nacos</span>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  budgetMeta,
  budgetState,
  claimsState,
  invalidateBudget,
  loadBudget as storeLoadBudget,
  loadClaims as storeLoadClaims,
  onExternalDataChange
} from '../utils/cloudStore'
import { getEmployee } from '../utils/session'
import { useCountUp } from '../utils/useCountUp'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'

const employee = getEmployee()
const loading = ref(false)
const cacheLoading = ref(false)

// Shared reactive budget + ledger so a claim submitted / cancelled on another
// tab updates this summary live.
const budget = budgetState
const claims = computed(() => claimsState.list)

const limitValue = Number(employee?.singleLimit) || 0
// Mirrors service-claim application.yml `expense.auto-approve-threshold` (Nacos Config).
const autoApprove = 1000

const totalDisplay = useCountUp(() => budget.totalBudget)
const usedDisplay = useCountUp(() => budget.usedBudget, { delay: 70 })
const remainingDisplay = useCountUp(() => budget.remainingBudget, { delay: 140 })

const kpis = computed(() => [
  {
    key: 'allocation',
    label: t('budget.allocation'),
    value: formatMoney(totalDisplay.value),
    foot: budget.fiscalQuarter || '—',
    delay: 0
  },
  {
    key: 'spent',
    label: t('budget.spent'),
    value: formatMoney(usedDisplay.value),
    foot: `${targetPercent.value}% ${t('dash.usedPct')}`,
    delay: 60
  },
  {
    key: 'remaining',
    label: t('budget.remaining'),
    value: formatMoney(remainingDisplay.value),
    foot: budget.departmentName || '—',
    delay: 120
  }
])

const targetPercent = computed(() => {
  const total = Number(budget.totalBudget) || 0
  if (!total) return 0
  return Math.min(100, Math.round((Number(budget.usedBudget) / total) * 100))
})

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

// ---------- category utilization ----------
const CATEGORY_ORDER = ['TRAVEL', 'HOTEL', 'CLIENT_MEAL', 'EQUIPMENT']
const CAT_COLORS = {
  TRAVEL: '#4f46e5',
  HOTEL: '#7c3aed',
  CLIENT_MEAL: '#0ea5e9',
  EQUIPMENT: '#f59e0b'
}
const CAT_KEYS = {
  TRAVEL: 'dash.catTravel',
  HOTEL: 'dash.catHotel',
  CLIENT_MEAL: 'dash.catMeal',
  EQUIPMENT: 'dash.catEquipment'
}
const SPEND_STATUSES = ['APPROVED', 'PENDING', 'PENDING_REVIEW']

const categoryRows = computed(() => {
  const weights = { TRAVEL: 0, HOTEL: 0, CLIENT_MEAL: 0, EQUIPMENT: 0 }
  claims.value.forEach((claim) => {
    if (SPEND_STATUSES.includes(claim.status)) {
      weights[claim.category] = (weights[claim.category] || 0) + Number(claim.amount || 0)
    }
  })
  const weightTotal = Object.values(weights).reduce((sum, value) => sum + value, 0)

  // Reconcile category weights onto the authoritative department spent figure.
  const base = Number(budget.usedBudget) || 0
  const rows = CATEGORY_ORDER.map((code) => {
    const amount = weightTotal > 0 && base > 0 ? (weights[code] / weightTotal) * base : 0
    return { code, label: t(CAT_KEYS[code]), color: CAT_COLORS[code], amount }
  }).filter((row) => row.amount > 0)

  const total = rows.reduce((sum, row) => sum + row.amount, 0) || 1
  return rows.map((row) => ({ ...row, pct: Math.round((row.amount / total) * 100) }))
})

// ---------- helpers ----------
function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

async function loadBudget({ evict = false } = {}) {
  if (!employee?.departmentId) return
  loading.value = true
  try {
    await storeLoadBudget({ evict })
    animateBar()
  } catch (error) {
    ElMessage.error(error.message || t('dash.loadError'))
  } finally {
    loading.value = false
  }
}

async function loadClaims() {
  if (!employee?.id) return
  try {
    await storeLoadClaims()
  } catch {
    claimsState.list = []
  }
}

function refresh() {
  loadBudget()
  loadClaims()
}

// "Refresh / Evict Cache": mimic the @CacheEvict of a mutation, forcing the
// next read back through the database (→ MISS) and repopulating Redis.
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

let stopExternal = null

onMounted(() => {
  if (employee?.departmentId) {
    loadBudget()
    loadClaims()
  }
  // Reload when a claim is submitted / cancelled on another route or tab.
  stopExternal = onExternalDataChange(() => {
    loadBudget()
    loadClaims()
  })
})

onUnmounted(() => {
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

/* ---------- KPI strip ---------- */
.kpi-strip {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.kpi-card {
  display: flex;
  flex-direction: column;
  gap: 9px;
  min-width: 0;
  background-image:
    radial-gradient(132% 98% at -6% 122%, rgba(99, 102, 241, 0.2), transparent 60%),
    radial-gradient(96% 78% at 26% 134%, rgba(129, 140, 248, 0.14), transparent 62%);
  background-repeat: no-repeat;
}

.kpi-label {
  color: var(--ec-text-faint);
}

.kpi-value {
  font-family: var(--ec-mono);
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

/* ---------- utilization ---------- */
.head-meta {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.meta-chip {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 9.5px;
  color: var(--ec-text-dim);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

/* ---------- Redis cache badge ---------- */
.cache-badge {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 4px 11px;
  border-radius: 999px;
  font-family: var(--ec-mono);
  font-size: 10.5px;
  font-weight: 600;
  letter-spacing: 0.02em;
  white-space: nowrap;
  border: 1px solid transparent;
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
}

.cache-ms {
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  font-feature-settings: 'tnum' 1;
  opacity: 0.85;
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
  font-size: clamp(12.5px, 0.5vw + 10.5px, 15px);
  font-weight: 600;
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

/* ---------- category list ---------- */
.cat-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
}

.cat-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 6px 12px;
  padding: 12px 0;
  border-top: 1px solid var(--ec-border-soft);
}

.cat-row:first-child {
  border-top: none;
}

.cat-head {
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.cat-name {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--ec-text);
}

.cat-dot {
  width: 9px;
  height: 9px;
  border-radius: 3px;
}

.cat-amt {
  font-family: var(--ec-mono);
  font-weight: 600;
  color: var(--ec-text);
  white-space: nowrap;
}

.cat-bar {
  height: 8px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.cat-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  transition: width 0.6s var(--ec-ease-out);
}

.cat-pct {
  min-width: 42px;
  text-align: end;
  font-family: var(--ec-mono);
  font-size: 12px;
  color: var(--ec-text-faint);
}

.cat-empty {
  display: grid;
  place-items: center;
  min-height: 180px;
  font-size: 13px;
  color: var(--ec-text-faint);
  text-align: center;
}

/* ---------- policy / cache / config ---------- */
.live-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-family: var(--ec-mono);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: var(--ec-ok);
}

.live-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: var(--ec-ok);
  box-shadow: 0 0 7px rgba(22, 163, 74, 0.6);
}

.policy-row,
.gov-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 0;
  border-top: 1px solid var(--ec-border-soft);
}

.policy-row:first-of-type,
.gov-row:first-of-type {
  border-top: none;
}

.policy-text {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.policy-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--ec-text);
}

.policy-hint {
  font-size: 11px;
  color: var(--ec-text-faint);
}

.policy-val {
  font-family: var(--ec-mono);
  font-size: 15px;
  font-weight: 700;
  color: var(--ec-text);
  white-space: nowrap;
}

.tile-hint {
  margin: 0 0 6px;
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

.gov-row-name {
  font-size: 12.5px;
  color: var(--ec-text-dim);
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.gov-tag {
  flex: 0 0 auto;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--ec-cobalt-strong);
  background: var(--ec-cobalt-soft);
  border: 1px solid rgba(79, 70, 229, 0.22);
  white-space: nowrap;
}

.gov-tag.is-evict {
  color: #b45309;
  background: rgba(217, 119, 6, 0.1);
  border-color: rgba(217, 119, 6, 0.26);
}

.gov-tag.is-config {
  color: #15803d;
  background: rgba(22, 163, 74, 0.1);
  border-color: rgba(22, 163, 74, 0.26);
}

@media (max-width: 992px) {
  .kpi-strip {
    grid-template-columns: 1fr;
  }
}
</style>
