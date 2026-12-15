<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('intel.title') }}</h1>
        <p class="page-sub">{{ t('intel.subtitle') }}</p>
      </div>
      <div class="head-tools">
        <el-select v-model="period" size="default" class="tool-select" :aria-label="t('common.period')">
          <el-option v-for="opt in periodOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
        <el-select v-model="dept" size="default" class="tool-select" :aria-label="t('common.department')">
          <el-option :label="t('common.all')" value="ALL" />
          <el-option v-for="d in departments" :key="d.id" :label="d.name" :value="d.id" />
        </el-select>
        <el-select v-model="category" size="default" class="tool-select" :aria-label="t('common.category')">
          <el-option :label="t('common.all')" value="ALL" />
          <el-option v-for="c in categories" :key="c.code" :label="c.label" :value="c.code" />
        </el-select>
      </div>
    </div>

    <!-- executive KPI summary -->
    <section class="kpi-grid">
      <article v-for="card in kpis" :key="card.key" v-reveal class="tile kpi-card">
        <span class="card-arrow corner" aria-hidden="true">↗</span>
        <span class="kpi-label mono-label">{{ card.label }}</span>
        <b class="kpi-value tnum" :class="card.tone">{{ card.value }}</b>
        <span class="kpi-foot">{{ card.foot }}</span>
      </article>
    </section>

    <!-- trend + breakdown -->
    <section class="bento mt">
      <div v-reveal class="tile span-7">
        <h2 class="tile-title">{{ t('intel.trendTitle') }}</h2>
        <p class="tile-hint">{{ t('intel.trendHint') }}</p>

        <div class="bars">
          <div v-for="bar in trendBars" :key="bar.month" class="bar-col">
            <span class="bar-val tnum">{{ formatCompact(bar.value) }}</span>
            <div class="bar-track">
              <span class="bar-fill" :style="{ height: bar.pct + '%' }"></span>
            </div>
            <span class="bar-lbl mono-label">{{ bar.month.slice(5) }}</span>
          </div>
        </div>
      </div>

      <div v-reveal="{ delay: 90 }" class="tile span-5">
        <h2 class="tile-title">
          <span>{{ t('intel.breakdownTitle') }}</span>
          <span class="seg" role="group">
            <button
              v-for="opt in breakdownTabs"
              :key="opt.value"
              type="button"
              class="seg-btn"
              :class="{ 'is-active': breakdown === opt.value }"
              @click="breakdown = opt.value"
            >
              {{ opt.label }}
            </button>
          </span>
        </h2>

        <ul class="bd-list">
          <li v-for="row in breakdownRows" :key="row.key" class="bd-row">
            <div class="bd-head">
              <span class="bd-name">{{ row.name }}</span>
              <span class="bd-amt tnum">{{ formatMoney(row.value) }}</span>
            </div>
            <div class="bd-bar">
              <span class="bd-fill" :style="{ width: row.pct + '%', background: row.color }"></span>
            </div>
            <span class="bd-pct tnum">{{ row.pct }}%</span>
          </li>
        </ul>
      </div>
    </section>

    <!-- anomaly alerts -->
    <section class="bento mt">
      <div v-reveal class="tile span-12 no-lift">
        <h2 class="tile-title">{{ t('intel.alertsTitle') }}</h2>
        <el-table :data="alertRows" :empty-text="t('intel.noAlerts')" style="width: 100%">
          <el-table-column :label="t('intel.thName')" min-width="220">
            <template #default="{ row }">
              <span class="alert-kind">
                <span class="sev-dot" :class="`sev-${row.sev}`" aria-hidden="true"></span>
                {{ row.title }}
              </span>
            </template>
          </el-table-column>
          <el-table-column :label="t('common.department')" prop="dept" min-width="150" />
          <el-table-column :label="t('intel.alertDetected')" prop="detected" min-width="150" />
          <el-table-column :label="t('intel.alertImpact')" align="right" min-width="150">
            <template #default="{ row }">
              <span class="tnum">{{ formatMoney(row.impact) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('common.status')" align="right" min-width="130">
            <template #default="{ row }">
              <el-tag :type="sevType(row.sev)" effect="light" round>{{ sevLabel(row.sev) }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'

/**
 * Executive enterprise-spend overview.
 *
 * All figures below are structured mock data shaped like the domain model
 * (employee / budget / claim). They are intentionally NOT fetched yet:
 * // TODO: aggregate live figures through the API gateway once an executive
 * // analytics endpoint exists, e.g. combine GET /service-claim/claim/list/{empId}
 * // (service-claim) with GET /service-budget/budget/dept/{deptId} (service-budget).
 */

const period = ref('30')
const dept = ref('ALL')
const category = ref('ALL')
const breakdown = ref('dept')

const departments = [
  { id: 1, name: 'R&D Center' },
  { id: 2, name: 'Enterprise Sales' },
  { id: 3, name: 'Marketing' },
  { id: 4, name: 'Operations' },
  { id: 5, name: 'Finance' }
]

const CAT_COLORS = {
  TRAVEL: '#4f46e5',
  HOTEL: '#7c3aed',
  CLIENT_MEAL: '#0891b2',
  EQUIPMENT: '#d97706'
}

const categories = computed(() => [
  { code: 'TRAVEL', label: t('dash.catTravel'), value: 52400 },
  { code: 'HOTEL', label: t('dash.catHotel'), value: 38900 },
  { code: 'CLIENT_MEAL', label: t('dash.catMeal'), value: 21600 },
  { code: 'EQUIPMENT', label: t('dash.catEquipment'), value: 34200 }
])

const periodOptions = computed(() => [
  { value: '30', label: t('intel.periodM30') },
  { value: '90', label: t('intel.periodM90') },
  { value: 'qtd', label: t('intel.periodQtd') },
  { value: 'ytd', label: t('intel.periodYtd') }
])

const breakdownTabs = computed(() => [
  { value: 'dept', label: t('intel.byDept') },
  { value: 'category', label: t('intel.byCategory') }
])

// rolling 6-month burn (most recent last)
const TREND = [
  { month: '2026-07', value: 41200 },
  { month: '2026-08', value: 38600 },
  { month: '2026-09', value: 52300 },
  { month: '2026-10', value: 47800 },
  { month: '2026-11', value: 56900 },
  { month: '2026-12', value: 61400 }
]

const DEPT_BREAKDOWN = [
  { id: 1, name: 'R&D Center', value: 68400, color: '#4f46e5' },
  { id: 2, name: 'Enterprise Sales', value: 54900, color: '#7c3aed' },
  { id: 3, name: 'Marketing', value: 31200, color: '#0891b2' },
  { id: 4, name: 'Operations', value: 18800, color: '#d97706' },
  { id: 5, name: 'Finance', value: 12300, color: '#16a34a' }
]

const ALERT_SOURCE = [
  { id: 'A-2041', kind: 'spike', sev: 'high', dept: 'Marketing', detected: '2026-12-09 14:22', impact: 12400 },
  { id: 'A-2039', kind: 'budget', sev: 'high', dept: 'Enterprise Sales', detected: '2026-12-08 09:05', impact: 8600 },
  { id: 'A-2036', kind: 'dup', sev: 'medium', dept: 'R&D Center', detected: '2026-12-07 18:41', impact: 1980 },
  { id: 'A-2033', kind: 'policy', sev: 'medium', dept: 'Operations', detected: '2026-12-06 11:17', impact: 3400 },
  { id: 'A-2029', kind: 'spike', sev: 'low', dept: 'Finance', detected: '2026-12-04 16:58', impact: 720 }
]

const KIND_KEYS = {
  spike: 'intel.spikeTitle',
  dup: 'intel.dupTitle',
  policy: 'intel.policyTitle',
  budget: 'intel.budgetTitle'
}

const SEV_TYPE = { high: 'danger', medium: 'warning', low: 'info' }
const SEV_KEYS = { high: 'intel.sevHigh', medium: 'intel.sevMedium', low: 'intel.sevLow' }

const alertRows = computed(() =>
  ALERT_SOURCE.filter((a) => (dept.value === 'ALL' ? true : a.dept === deptName(dept.value))).map(
    (a) => ({ ...a, title: t(KIND_KEYS[a.kind]) })
  )
)

function deptName(id) {
  return departments.find((d) => d.id === id)?.name
}

// ---- filtered trend ----
const windowSize = computed(() => ({ 30: 1, 90: 3, qtd: 3, ytd: 6 }[period.value] || 3))

const trendBars = computed(() => {
  const slice = TREND.slice(-windowSize.value)
  const max = Math.max(...slice.map((s) => s.value), 1)
  return slice.map((s) => ({ ...s, pct: Math.round((s.value / max) * 100) }))
})

const monthlyBurn = computed(() => {
  const slice = TREND.slice(-windowSize.value)
  return Math.round(slice.reduce((sum, s) => sum + s.value, 0) / slice.length)
})

const runRate = computed(() => TREND[TREND.length - 1].value * 3)
const ALLOCATION = 250000

const variance = computed(() => ALLOCATION - runRate.value)

const kpis = computed(() => [
  {
    key: 'burn',
    label: t('intel.kpiBurn'),
    value: formatMoney(monthlyBurn.value),
    foot: t('intel.kpiBurnFoot')
  },
  {
    key: 'runRate',
    label: t('intel.kpiRunRate'),
    value: formatMoney(runRate.value),
    foot: t('intel.kpiRunRateFoot')
  },
  {
    key: 'variance',
    label: t('intel.kpiVariance'),
    value: `${variance.value >= 0 ? '+' : '−'}${formatMoney(Math.abs(variance.value))}`,
    foot: t('intel.kpiVarianceFoot'),
    tone: variance.value >= 0 ? 'is-ok' : 'is-over'
  },
  {
    key: 'anomalies',
    label: t('intel.kpiAnomalies'),
    value: String(alertRows.value.length),
    foot: t('intel.kpiAnomaliesFoot')
  }
])

// ---- breakdown ----
const breakdownRows = computed(() => {
  const source =
    breakdown.value === 'dept'
      ? DEPT_BREAKDOWN.filter((r) => (dept.value === 'ALL' ? true : r.id === dept.value))
      : categories.value
          .filter((c) => (category.value === 'ALL' ? true : c.code === category.value))
          .map((c) => ({ key: c.code, name: c.label, value: c.value, color: CAT_COLORS[c.code] }))

  const rows = source.map((r) => ({ key: r.key ?? r.id ?? r.name, name: r.name, value: r.value, color: r.color }))
  const max = Math.max(...rows.map((r) => r.value), 1)
  return rows.map((r) => ({ ...r, pct: Math.round((r.value / max) * 100) }))
})

// ---- helpers ----
function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

function formatCompact(value) {
  const num = Number(value) || 0
  return num >= 1000 ? `${(num / 1000).toFixed(1)}k` : String(num)
}

function sevType(sev) {
  return SEV_TYPE[sev] || 'info'
}

function sevLabel(sev) {
  return t(SEV_KEYS[sev])
}
</script>

<style scoped>
.mt {
  margin-top: 16px;
}

.head-tools {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.tool-select {
  width: 168px;
}

.tile-hint {
  margin: -6px 0 14px;
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

/* ---------- KPI grid ---------- */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(215px, 1fr));
  gap: 16px;
}

.kpi-card {
  display: flex;
  flex-direction: column;
  gap: 9px;
  min-width: 0;
  background-image:
    radial-gradient(132% 98% at -6% 122%, rgba(99, 102, 241, 0.18), transparent 60%),
    radial-gradient(96% 78% at 26% 134%, rgba(129, 140, 248, 0.12), transparent 62%);
  background-repeat: no-repeat;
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

.kpi-value.is-ok {
  color: var(--ec-ok);
}

.kpi-value.is-over {
  color: var(--ec-danger);
}

.kpi-foot {
  font-size: 12px;
  color: var(--ec-text-dim);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ---------- trend bars ---------- */
.bars {
  display: flex;
  gap: 12px;
  height: 196px;
  align-items: flex-end;
}

.bar-col {
  flex: 1 1 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  height: 100%;
  min-width: 0;
}

.bar-val {
  font-family: var(--ec-mono);
  font-size: 11px;
  color: var(--ec-text-dim);
}

.bar-track {
  flex: 1 1 auto;
  width: 100%;
  display: flex;
  align-items: flex-end;
}

.bar-fill {
  display: block;
  width: 100%;
  border-radius: 8px 8px 3px 3px;
  background: linear-gradient(180deg, #818cf8, #4f46e5);
  transition: height 0.7s var(--ec-ease-out);
}

.bar-lbl {
  font-size: 9.5px;
}

/* ---------- segmented toggle ---------- */
.seg {
  display: inline-flex;
  gap: 2px;
  padding: 3px;
  border-radius: 999px;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.seg-btn {
  padding: 4px 11px;
  border: none;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
  color: var(--ec-text-dim);
  background: transparent;
  transition: background 0.16s ease, color 0.16s ease;
}

.seg-btn.is-active {
  color: #ffffff;
  background: var(--ec-cobalt);
}

/* ---------- breakdown list ---------- */
.bd-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
}

.bd-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 6px 12px;
  padding: 12px 0;
  border-top: 1px solid var(--ec-border-soft);
}

.bd-row:first-child {
  border-top: none;
}

.bd-head {
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.bd-name {
  font-size: 13px;
  color: var(--ec-text);
}

.bd-amt {
  font-family: var(--ec-mono);
  font-weight: 600;
  color: var(--ec-text);
  white-space: nowrap;
}

.bd-bar {
  height: 8px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.bd-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  transition: width 0.6s var(--ec-ease-out);
}

.bd-pct {
  min-width: 42px;
  text-align: end;
  font-family: var(--ec-mono);
  font-size: 12px;
  color: var(--ec-text-faint);
}

/* ---------- alerts ---------- */
.alert-kind {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  color: var(--ec-text);
  font-weight: 500;
}

.sev-dot {
  width: 8px;
  height: 8px;
  flex: 0 0 auto;
  border-radius: 999px;
}

.sev-dot.sev-high {
  background: var(--ec-danger);
}

.sev-dot.sev-medium {
  background: var(--ec-warn);
}

.sev-dot.sev-low {
  background: var(--ec-cyan);
}

@media (max-width: 640px) {
  .tool-select {
    width: 100%;
  }

  .head-tools {
    width: 100%;
  }
}
</style>
