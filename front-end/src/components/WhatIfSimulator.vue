<template>
  <div class="wifs">
    <header class="wifs-head">
      <div class="wifs-titles">
        <h2 class="wifs-title">{{ t('dash.simTitle') }}</h2>
        <p class="wifs-sub">{{ t('dash.simSubtitle') }}</p>
      </div>
      <div class="wifs-head-actions">
        <span v-if="loading" class="wifs-loading mono-label">{{ t('dash.simLoading') }}</span>
        <el-button
          type="primary"
          size="small"
          round
          class="wifs-export"
          @click="exportReport"
        >
          {{ t('dash.simExport') }}
        </el-button>
      </div>
    </header>

    <div class="wifs-body">
      <!-- controls -->
      <div class="wifs-controls">
        <label class="wifs-field">
          <span class="mono-label">{{ t('dash.simAmount') }}</span>
          <el-input-number
            v-model="amount"
            :min="0"
            :max="sliderMax"
            :step="100"
            :precision="0"
            controls-position="right"
            class="wifs-number"
          />
        </label>

        <label class="wifs-field">
          <span class="mono-label">{{ t('dash.simCategory') }}</span>
          <el-select v-model="category" class="wifs-select">
            <el-option v-for="c in CATEGORIES" :key="c" :label="c" :value="c" />
          </el-select>
        </label>

        <div class="wifs-slider">
          <el-slider v-model="amount" :min="0" :max="sliderMax" :step="100" :show-tooltip="false" />
          <div class="wifs-slider-scale mono-label tnum">
            <span>0</span>
            <span>{{ fmtCompact(sliderMax) }}</span>
          </div>
        </div>
      </div>

      <!-- projection -->
      <div class="wifs-result">
        <SimulationCard v-if="simulation" :simulation="simulation" />
        <div v-else class="wifs-placeholder" :class="{ 'is-error': !!error }">
          {{ error || t('dash.simLoading') }}
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import SimulationCard from './SimulationCard.vue'
import { simulateBudget } from '../api/assistant'
import {
  budgetMeta,
  budgetState,
  claimsState,
  loadBudget,
  loadClaims,
  onExternalDataChange
} from '../utils/cloudStore'
import { getEmployee } from '../utils/session'
import { t } from '../utils/i18n'

const CATEGORIES = ['Travel', 'Equipment', 'Meals', 'Office', 'Other']

const employee = getEmployee()

const category = ref('Travel')
const amount = ref(0)
const simulation = ref(null)
const loading = ref(false)
const error = ref('')

// Slider ceiling: comfortably above the department allocation so an over-budget
// scenario is reachable (falls back to 10,000 when no budget is loaded yet).
const sliderMax = computed(() => {
  const total = Number(budgetState.totalBudget) || 0
  const base = Math.max(total, 10000)
  return Math.ceil(base / 1000) * 1000
})

function fmtCompact(value) {
  const n = Number(value) || 0
  if (n >= 1000) return `${Math.round(n / 1000)}k`
  return String(n)
}

let debounceTimer = null

async function runSimulation() {
  const value = Number(amount.value)
  if (Number.isNaN(value) || value < 0) {
    error.value = t('dash.simError')
    simulation.value = null
    return
  }
  loading.value = true
  error.value = ''
  try {
    simulation.value = await simulateBudget({ amount: value, category: category.value })
  } catch (e) {
    error.value = e?.message || t('dash.simError')
    simulation.value = null
  } finally {
    loading.value = false
  }
}

function scheduleSimulation() {
  if (debounceTimer) clearTimeout(debounceTimer)
  debounceTimer = setTimeout(runSimulation, 220)
}

watch([amount, category], scheduleSimulation)

// ---------------------------------------------------- executive CSV export ---

function num(value) {
  const n = Number(value)
  return Number.isNaN(n) ? 0 : n
}

function money(value) {
  return num(value).toFixed(2)
}

function csvCell(value) {
  const s = value == null ? '' : String(value)
  return /[",\r\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s
}

function buildReportRows() {
  const emp = getEmployee() || {}
  const budget = budgetState
  const claims = Array.isArray(claimsState.list) ? claimsState.list : []

  const byStatus = claims.reduce((acc, claim) => {
    const key = claim.status === 'PENDING_REVIEW' ? 'PENDING' : claim.status || 'UNKNOWN'
    acc[key] = (acc[key] || 0) + 1
    return acc
  }, {})
  const requestedTotal = claims.reduce((sum, claim) => sum + num(claim.amount), 0)
  const usedPct =
    num(budget.totalBudget) > 0
      ? Math.round((num(budget.usedBudget) / num(budget.totalBudget)) * 100)
      : 0

  const rows = [['Section', 'Metric', 'Value', 'Category', 'Notes']]

  rows.push(['Report', 'Generated at', new Date().toISOString(), '', 'Executive budget & claim export'])
  rows.push(['Report', 'Employee', emp.empName || '', '', emp.empCode || ''])
  rows.push(['Report', 'Department', budget.departmentName || emp.departmentName || '', '', emp.role || ''])
  rows.push(['Report', 'Quarter', budget.fiscalQuarter || '', '', ''])

  rows.push(['Budget', 'Total budget', money(budget.totalBudget), '', 'CNY'])
  rows.push(['Budget', 'Used', money(budget.usedBudget), '', `${usedPct}% of total (CNY)`])
  rows.push(['Budget', 'Remaining', money(budget.remainingBudget), '', 'CNY'])
  rows.push(['Budget', 'Utilization', `${usedPct}%`, '', ''])

  rows.push(['Claims', 'Total claims', claims.length, '', ''])
  rows.push(['Claims', 'Approved', byStatus.APPROVED || 0, '', ''])
  rows.push(['Claims', 'Pending review', byStatus.PENDING || 0, '', ''])
  rows.push(['Claims', 'Rejected', byStatus.REJECTED || 0, '', ''])
  rows.push(['Claims', 'Cancelled', byStatus.CANCELLED || 0, '', ''])
  rows.push(['Claims', 'Requested total', money(requestedTotal), '', 'CNY'])

  const sim = simulation.value
  if (sim) {
    rows.push(['What-If', 'Scenario amount', money(sim.amount), sim.category || '', 'CNY'])
    rows.push(['What-If', 'Projected used', money(sim.projectedUsed), sim.category || '', 'CNY'])
    rows.push(['What-If', 'Projected remaining', money(sim.projectedRemaining), sim.category || '', 'CNY'])
    rows.push(['What-If', 'Projected burn', `${sim.projectedBurnPercent}%`, sim.category || '', ''])
    rows.push(['What-If', 'Status', sim.status || '', sim.category || '', ''])
    rows.push([
      'What-If',
      'Within single-claim limit',
      sim.withinSingleClaimLimit ? 'YES' : 'NO',
      sim.category || '',
      `limit ${money(sim.singleClaimLimit)} CNY`
    ])
    rows.push(['What-If', 'Within budget', sim.withinBudget ? 'YES' : 'NO', sim.category || '', ''])
    rows.push(['What-If', 'Explanation', sim.explanation || '', sim.category || '', ''])
  } else {
    rows.push(['What-If', 'Scenario', '(none)', '', 'Run a simulation to include a scenario'])
  }

  return rows
}

function exportReport() {
  const rows = buildReportRows()
  const csv = rows.map((row) => row.map(csvCell).join(',')).join('\r\n')
  const blob = new Blob([`\ufeff${csv}`], { type: 'text/csv;charset=utf-8;' })
  const stamp = new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-')
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = `expense-cloud-executive-report-${stamp}.csv`
  document.body.appendChild(anchor)
  anchor.click()
  anchor.remove()
  URL.revokeObjectURL(url)
  ElMessage.success(t('dash.simExported'))
}

// ------------------------------------------------------------------ life ---

let unsubscribe = null

onMounted(async () => {
  // Warm the shared store so the first projection uses the real budget.
  try {
    if (!budgetMeta.loaded) await loadBudget()
  } catch {
    /* provider down — the projection degrades to single-claim-limit checks */
  }
  try {
    if (!claimsState.list.length) await loadClaims()
  } catch {
    /* provider down — claim counts fall back to zero */
  }

  amount.value = Math.min(Number(employee?.singleLimit) || 1000, sliderMax.value)
  await runSimulation()

  // Re-project whenever budget/claims change elsewhere (e.g. after a claim).
  unsubscribe = onExternalDataChange(() => {
    runSimulation()
  })
})

onUnmounted(() => {
  if (debounceTimer) clearTimeout(debounceTimer)
  if (typeof unsubscribe === 'function') unsubscribe()
})
</script>

<style scoped>
.wifs {
  position: relative;
  padding: 18px;
  border-radius: 16px;
  background: var(--ec-surface, #ffffff);
  border: 1px solid var(--ec-border, #e5e7eb);
  box-shadow: var(--ec-shadow-lg, 0 20px 40px -24px rgba(15, 23, 42, 0.4));
}

.wifs-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 14px;
}

.wifs-title {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--ec-text, #0f172a);
}

.wifs-sub {
  margin: 4px 0 0;
  font-size: 11.5px;
  color: var(--ec-text-faint, #94a3b8);
}

.wifs-head-actions {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.wifs-loading {
  font-size: 10.5px;
  color: var(--ec-text-faint, #94a3b8);
}

.wifs-body {
  display: grid;
  grid-template-columns: minmax(240px, 340px) 1fr;
  gap: 18px;
}

.wifs-controls {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.wifs-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.wifs-field .mono-label {
  font-size: 10.5px;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  color: var(--ec-text-faint, #94a3b8);
}

.wifs-number,
.wifs-select {
  width: 100%;
}

.wifs-slider {
  padding: 0 4px;
}

.wifs-slider-scale {
  display: flex;
  justify-content: space-between;
  margin-top: -2px;
  font-size: 10px;
  color: var(--ec-text-faint, #94a3b8);
}

.wifs-result {
  min-width: 0;
}

.wifs-placeholder {
  display: grid;
  place-items: center;
  height: 100%;
  min-height: 180px;
  padding: 20px;
  text-align: center;
  font-size: 12px;
  color: var(--ec-text-faint, #94a3b8);
  border-radius: 14px;
  border: 1px dashed var(--ec-border, #e5e7eb);
}

.wifs-placeholder.is-error {
  color: #b91c1c;
  border-color: rgba(239, 68, 68, 0.4);
}

@media (max-width: 900px) {
  .wifs-body {
    grid-template-columns: 1fr;
  }
}
</style>
