<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('fc.title') }}</h1>
        <p class="page-sub">{{ t('fc.subtitle') }}</p>
      </div>
      <div class="head-tools">
        <span class="mono-label forecast-tag">{{ t('fc.forecastHint') }}</span>
        <el-button type="primary" @click="openDialog">{{ t('fc.requestCta') }}</el-button>
      </div>
    </div>

    <!-- allocation KPIs -->
    <section class="kpi-grid">
      <article v-for="card in kpis" :key="card.key" v-reveal class="tile kpi-card">
        <span class="card-arrow corner" aria-hidden="true">↗</span>
        <span class="kpi-label mono-label">{{ card.label }}</span>
        <b class="kpi-value tnum" :class="card.tone">{{ card.value }}</b>
        <span class="kpi-foot">{{ card.foot }}</span>
      </article>
    </section>

    <!-- cost centers -->
    <section class="bento mt">
      <div v-reveal class="tile span-12 no-lift">
        <h2 class="tile-title">{{ t('fc.tableTitle') }}</h2>
        <el-table :data="centers" style="width: 100%" :empty-text="t('common.noData')">
          <el-table-column :label="t('fc.thCostCenter')" prop="name" min-width="180" />
          <el-table-column :label="t('fc.thOwner')" prop="owner" min-width="140" />
          <el-table-column :label="t('fc.thAllocated')" align="right" min-width="150">
            <template #default="{ row }">
              <span class="tnum">{{ formatMoney(row.allocated) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('fc.thCommitted')" align="right" min-width="150">
            <template #default="{ row }">
              <span class="tnum">{{ formatMoney(row.committed) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('fc.thRemaining')" align="right" min-width="150">
            <template #default="{ row }">
              <span class="tnum">{{ formatMoney(row.allocated - row.committed) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('fc.thUtil')" min-width="180">
            <template #default="{ row }">
              <div class="util">
                <div class="util-bar">
                  <span class="util-fill" :class="utilClass(row)" :style="{ width: utilPct(row) + '%' }"></span>
                </div>
                <span class="util-pct tnum">{{ utilPct(row) }}%</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column :label="t('fc.thForecast')" align="right" min-width="150">
            <template #default="{ row }">
              <span class="tnum" :class="{ 'is-over': row.forecast > row.allocated }">
                {{ formatMoney(row.forecast) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column :label="t('fc.thPace')" align="right" min-width="130">
            <template #default="{ row }">
              <el-tag :type="paceType(row.pace)" effect="light" round>{{ paceLabel(row.pace) }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>

    <!-- reallocation request dialog -->
    <el-dialog v-model="dialogVisible" :title="t('fc.requestTitle')" width="480px">
      <div class="form">
        <label class="field">
          <span class="mono-label">{{ t('fc.fromCenter') }}</span>
          <el-select v-model="form.from" :placeholder="t('fc.fromCenter')" style="width: 100%">
            <el-option v-for="c in centers" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </label>
        <label class="field">
          <span class="mono-label">{{ t('fc.toCenter') }}</span>
          <el-select v-model="form.to" :placeholder="t('fc.toCenter')" style="width: 100%">
            <el-option v-for="c in centers" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </label>
        <label class="field">
          <span class="mono-label">{{ t('fc.amountLabel') }}</span>
          <el-input-number v-model="form.amount" :min="0" :step="1000" style="width: 100%" />
        </label>
        <label class="field">
          <span class="mono-label">{{ t('fc.reasonLabel') }}</span>
          <el-input v-model="form.reason" type="textarea" :rows="3" :placeholder="t('fc.reasonHint')" />
        </label>
      </div>
      <template #footer>
        <el-button round @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" round @click="submitRequest">{{ t('fc.submitRequest') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'

/**
 * Budget allocation & quarter-end forecasting by cost center.
 *
 * Cost-center figures are structured mock data shaped like t_department_budget
 * (allocated / committed / remaining / forecast).
 * // TODO: replace the mock `centers` with live data from the budget service,
 * // e.g. GET /service-budget/budget/dept/{deptId} per cost center through the
 * // gateway, and POST the reallocation request to a finance endpoint once it
 * // exists.
 */

const dialogVisible = ref(false)

const centers = ref([
  { id: 1, name: 'R&D Center', owner: 'A. Rahman', allocated: 200000, committed: 132000, forecast: 186000, pace: 'onTrack' },
  { id: 2, name: 'Enterprise Sales', owner: 'L. Chen', allocated: 150000, committed: 141000, forecast: 171000, pace: 'behind' },
  { id: 3, name: 'Marketing', owner: 'S. Patel', allocated: 90000, committed: 42000, forecast: 78000, pace: 'ahead' },
  { id: 4, name: 'Operations', owner: 'M. Novak', allocated: 80000, committed: 51000, forecast: 82000, pace: 'behind' },
  { id: 5, name: 'Finance', owner: 'K. Ibrahim', allocated: 60000, committed: 23000, forecast: 48000, pace: 'onTrack' }
])

const form = reactive({ from: '', to: '', amount: 0, reason: '' })

const totals = computed(() =>
  centers.value.reduce(
    (acc, c) => {
      acc.allocated += c.allocated
      acc.committed += c.committed
      acc.forecast += c.forecast
      return acc
    },
    { allocated: 0, committed: 0, forecast: 0 }
  )
)

const kpis = computed(() => [
  { key: 'allocated', label: t('fc.kpiAllocated'), value: formatMoney(totals.value.allocated), foot: t('fc.kpiAllocatedFoot') },
  { key: 'committed', label: t('fc.kpiCommitted'), value: formatMoney(totals.value.committed), foot: t('fc.kpiCommittedFoot') },
  {
    key: 'remaining',
    label: t('fc.kpiRemaining'),
    value: formatMoney(totals.value.allocated - totals.value.committed),
    foot: t('fc.kpiRemainingFoot')
  },
  {
    key: 'forecast',
    label: t('fc.kpiForecast'),
    value: formatMoney(totals.value.forecast),
    foot: t('fc.kpiForecastFoot'),
    tone: totals.value.forecast > totals.value.allocated ? 'is-over' : 'is-ok'
  }
])

const PACE_TYPE = { ahead: 'warning', onTrack: 'success', behind: 'info' }
const PACE_KEYS = { ahead: 'fc.paceAhead', onTrack: 'fc.paceOnTrack', behind: 'fc.paceBehind' }

function utilPct(row) {
  if (!row.allocated) return 0
  return Math.min(100, Math.round((row.committed / row.allocated) * 100))
}

function utilClass(row) {
  const pct = utilPct(row)
  if (pct >= 95) return 'is-over'
  if (pct >= 80) return 'is-watch'
  return 'is-ok'
}

function paceType(pace) {
  return PACE_TYPE[pace] || 'info'
}

function paceLabel(pace) {
  return t(PACE_KEYS[pace])
}

function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

function openDialog() {
  dialogVisible.value = true
}

function submitRequest() {
  // TODO: persist the reallocation request through the finance API.
  ElMessage.success(t('fc.requestSent'))
  dialogVisible.value = false
  form.from = ''
  form.to = ''
  form.amount = 0
  form.reason = ''
}
</script>

<style scoped>
.mt {
  margin-top: 16px;
}

.head-tools {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.forecast-tag {
  font-size: 9.5px;
}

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

.util {
  display: flex;
  align-items: center;
  gap: 10px;
}

.util-bar {
  flex: 1 1 auto;
  height: 8px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.util-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  transition: width 0.6s var(--ec-ease-out);
}

.util-fill.is-ok {
  background: linear-gradient(90deg, #4f46e5, #6366f1);
}

.util-fill.is-watch {
  background: linear-gradient(90deg, #d97706, #f59e0b);
}

.util-fill.is-over {
  background: linear-gradient(90deg, #dc2626, #f87171);
}

.util-pct {
  min-width: 40px;
  text-align: end;
  font-family: var(--ec-mono);
  font-size: 12px;
  color: var(--ec-text-dim);
}

.is-over {
  color: var(--ec-danger);
  font-weight: 600;
}

/* ---------- dialog form ---------- */
.form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

@media (max-width: 640px) {
  .head-tools {
    width: 100%;
  }
}
</style>
