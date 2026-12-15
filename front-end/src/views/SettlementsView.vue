<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('settle.title') }}</h1>
        <p class="page-sub">{{ t('settle.subtitle') }}</p>
      </div>
      <div class="head-tools">
        <el-input
          v-model="query"
          size="default"
          class="search-input"
          clearable
          :placeholder="t('settle.searchBatch')"
          :aria-label="t('settle.searchBatch')"
        />
        <el-select v-model="statusFilter" size="default" class="tool-select" :aria-label="t('settle.filterStatus')">
          <el-option :label="t('common.all')" value="ALL" />
          <el-option :label="t('settle.stQueued')" value="queued" />
          <el-option :label="t('settle.stProcessing')" value="processing" />
          <el-option :label="t('settle.stSettled')" value="settled" />
          <el-option :label="t('settle.stException')" value="exception" />
        </el-select>
        <el-button type="primary" :loading="running" @click="runBatch">{{ t('settle.runBatch') }}</el-button>
      </div>
    </div>

    <!-- settlement KPIs -->
    <section class="kpi-grid">
      <article v-for="card in kpis" :key="card.key" v-reveal class="tile kpi-card">
        <span class="card-arrow corner" aria-hidden="true">↗</span>
        <span class="kpi-label mono-label">{{ card.label }}</span>
        <b class="kpi-value tnum" :class="card.tone">{{ card.value }}</b>
        <span class="kpi-foot">{{ card.foot }}</span>
      </article>
    </section>

    <!-- batch table + summary -->
    <section class="bento mt">
      <div v-reveal class="tile span-8 no-lift">
        <h2 class="tile-title">{{ t('settle.batchesTitle') }}</h2>
        <el-table :data="filteredBatches" style="width: 100%" :empty-text="t('common.noData')">
          <el-table-column :label="t('settle.thBatch')" min-width="160">
            <template #default="{ row }">
              <span class="batch-id mono-label">{{ row.id }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('settle.thCycle')" prop="cycle" min-width="110" />
          <el-table-column :label="t('common.owner')" prop="owner" min-width="140" />
          <el-table-column :label="t('settle.thItems')" align="right" min-width="90">
            <template #default="{ row }">
              <span class="tnum">{{ row.items }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('settle.thAmount')" align="right" min-width="150">
            <template #default="{ row }">
              <span class="tnum">{{ formatMoney(row.amount) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('settle.thStatus')" min-width="140">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)" effect="light" round>{{ statusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="t('settle.thInitiated')" prop="initiated" min-width="170" />
        </el-table>
      </div>

      <div v-reveal="{ delay: 90 }" class="tile span-4">
        <h2 class="tile-title">{{ t('settle.runTitle') }}</h2>
        <p class="tile-hint">{{ t('settle.runHint') }}</p>

        <div class="summary-row">
          <span class="summary-name">{{ t('settle.totalPending') }}</span>
          <b class="summary-val tnum">{{ formatMoney(pendingTotal) }}</b>
        </div>
        <div class="summary-row">
          <span class="summary-name">{{ t('settle.settledCycle') }}</span>
          <b class="summary-val tnum is-ok">{{ formatMoney(settledTotal) }}</b>
        </div>
        <div class="summary-row">
          <span class="summary-name">{{ t('settle.exceptionNote') }}</span>
          <b class="summary-val tnum is-over">{{ exceptionCount }}</b>
        </div>

        <el-button type="primary" class="run-cta" :loading="running" @click="runBatch">
          {{ t('settle.runBatch') }}
        </el-button>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'

/**
 * Reconciliation & settlement tracking.
 *
 * Batch runs are structured mock data modelled on reimbursement settlement.
 * // TODO: hydrate from the claim/budget services through the gateway once a
 * // settlement endpoint is published, and POST the batch run to it instead of
 * // the local demo handler in `runBatch`.
 */

const query = ref('')
const statusFilter = ref('ALL')
const running = ref(false)

const batches = ref([
  { id: 'B-2026-12-A', cycle: '2026-12', owner: 'K. Ibrahim', items: 42, amount: 86400, status: 'settled', initiated: '2026-12-05 09:00' },
  { id: 'B-2026-12-B', cycle: '2026-12', owner: 'L. Chen', items: 18, amount: 39200, status: 'processing', initiated: '2026-12-09 08:30' },
  { id: 'B-2026-12-C', cycle: '2026-12', owner: 'S. Patel', items: 9, amount: 15800, status: 'queued', initiated: '2026-12-09 15:10' },
  { id: 'B-2026-11-D', cycle: '2026-11', owner: 'M. Novak', items: 27, amount: 52100, status: 'settled', initiated: '2026-11-28 10:00' },
  { id: 'B-2026-12-E', cycle: '2026-12', owner: 'A. Rahman', items: 4, amount: 9600, status: 'exception', initiated: '2026-12-08 12:20' }
])

const STATUS_TYPE = { queued: 'info', processing: 'warning', settled: 'success', exception: 'danger' }
const STATUS_KEYS = {
  queued: 'settle.stQueued',
  processing: 'settle.stProcessing',
  settled: 'settle.stSettled',
  exception: 'settle.stException'
}

const filteredBatches = computed(() => {
  const q = query.value.trim().toLowerCase()
  return batches.value.filter((b) => {
    const matchesStatus = statusFilter.value === 'ALL' || b.status === statusFilter.value
    const matchesQuery = !q || b.id.toLowerCase().includes(q) || b.owner.toLowerCase().includes(q)
    return matchesStatus && matchesQuery
  })
})

const countBy = (status) => batches.value.filter((b) => b.status === status).length

const pendingTotal = computed(
  () => batches.value.filter((b) => b.status === 'queued' || b.status === 'processing').reduce((s, b) => s + b.amount, 0)
)

const settledTotal = computed(
  () => batches.value.filter((b) => b.status === 'settled' && b.cycle === '2026-12').reduce((s, b) => s + b.amount, 0)
)

const exceptionCount = computed(() => countBy('exception'))

const kpis = computed(() => [
  { key: 'batches', label: t('settle.kpiBatches'), value: String(batches.value.length), foot: t('settle.kpiBatchesFoot') },
  { key: 'queued', label: t('settle.kpiQueued'), value: String(countBy('queued')), foot: t('settle.kpiQueuedFoot') },
  { key: 'processing', label: t('settle.kpiProcessing'), value: String(countBy('processing')), foot: t('settle.kpiProcessingFoot') },
  { key: 'settled', label: t('settle.kpiSettled'), value: String(countBy('settled')), foot: t('settle.kpiSettledFoot'), tone: 'is-ok' },
  { key: 'exceptions', label: t('settle.kpiExceptions'), value: String(exceptionCount.value), foot: t('settle.kpiExceptionsFoot'), tone: 'is-over' }
])

function statusType(status) {
  return STATUS_TYPE[status] || 'info'
}

function statusLabel(status) {
  return t(STATUS_KEYS[status])
}

function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

function runBatch() {
  if (running.value) return
  running.value = true
  // TODO: POST the batch run to the settlement service through the gateway.
  window.setTimeout(() => {
    running.value = false
    ElMessage.success(t('settle.runSuccess'))
  }, 700)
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

.search-input {
  width: 240px;
}

.tool-select {
  width: 168px;
}

.tile-hint {
  margin: -6px 0 14px;
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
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

.batch-id {
  font-size: 10.5px;
  color: var(--ec-text);
  letter-spacing: 0.06em;
}

.summary-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 0;
  border-top: 1px solid var(--ec-border-soft);
}

.summary-row:first-of-type {
  border-top: none;
}

.summary-name {
  font-size: 12.5px;
  color: var(--ec-text-dim);
}

.summary-val {
  font-family: var(--ec-mono);
  font-size: 14px;
  font-weight: 600;
  color: var(--ec-text);
  white-space: nowrap;
}

.summary-val.is-ok {
  color: var(--ec-ok);
}

.summary-val.is-over {
  color: var(--ec-danger);
}

.run-cta {
  width: 100%;
  margin-top: 16px;
}

@media (max-width: 640px) {
  .head-tools,
  .search-input,
  .tool-select {
    width: 100%;
  }
}
</style>
