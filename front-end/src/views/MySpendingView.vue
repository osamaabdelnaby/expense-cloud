<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('mySpend.title') }}</h1>
        <p class="page-sub">{{ t('mySpend.subtitle') }}</p>
      </div>
      <div class="head-tools">
        <span class="limit-chip">
          <span class="mono-label">{{ t('mySpend.allowance') }}</span>
          <b class="tnum">{{ formatMoney(limit) }}</b>
        </span>
      </div>
    </div>

    <!-- ---------- personal KPI strip ---------- -->
    <section class="kpi-grid">
      <article v-for="(kpi, i) in kpis" :key="kpi.key" v-reveal="{ delay: i * 60 }" class="tile kpi no-lift">
        <span class="kpi-label mono-label">{{ kpi.label }}</span>
        <b class="kpi-value tnum" :class="kpi.accent">{{ kpi.value }}</b>
        <span class="kpi-foot">{{ kpi.foot }}</span>
      </article>
    </section>

    <!-- ---------- category mix + status breakdown ---------- -->
    <section class="bento mt">
      <div v-reveal class="tile span-7 no-lift">
        <h2 class="tile-title">{{ t('mySpend.categoryTitle') }}</h2>

        <ul v-if="hasSpend" class="cat-list">
          <li v-for="row in categoryRows" :key="row.code" class="cat-row">
            <span class="cat-dot" :style="{ background: row.color }" aria-hidden="true"></span>
            <span class="cat-name">{{ row.label }}</span>
            <span class="cat-bar">
              <span class="cat-fill" :style="{ width: row.pct + '%', background: row.color }"></span>
            </span>
            <span class="cat-amt tnum">{{ formatMoney(row.amount) }}</span>
            <span class="cat-pct tnum">{{ row.pct }}%</span>
          </li>
        </ul>

        <div v-else class="empty">
          <b>{{ t('mySpend.empty') }}</b>
          <span>{{ t('mySpend.emptyHint') }}</span>
        </div>
      </div>

      <div v-reveal="{ delay: 90 }" class="tile span-5 no-lift">
        <h2 class="tile-title">{{ t('mySpend.statusTitle') }}</h2>

        <ul class="status-list">
          <li v-for="row in statusRows" :key="row.key" class="status-row">
            <el-tag :type="row.type" effect="light" round>{{ row.label }}</el-tag>
            <span class="status-amount tnum">{{ formatMoney(row.amount) }}</span>
            <span class="status-count tnum">{{ row.count }}</span>
          </li>
        </ul>
      </div>
    </section>

    <!-- ---------- recent personal claims ---------- -->
    <section class="bento mt">
      <div v-reveal class="tile span-12 no-lift">
        <div class="tile-title">
          <span>{{ t('mySpend.recentTitle') }}</span>
          <el-button link type="primary" size="small" @click="goClaims">{{ t('dash.viewAll') }}</el-button>
        </div>

        <el-table :data="recent" v-loading="loading" :empty-text="t('claim.noClaims')">
          <el-table-column :label="t('claim.tableClaimNo')" min-width="160">
            <template #default="{ row }">
              <span class="tnum">{{ row.claimNo }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('claim.tableCategory')" min-width="130">
            <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
          </el-table-column>
          <el-table-column :label="t('claim.tableAmount')" align="right" min-width="130">
            <template #default="{ row }">
              <span class="tnum">{{ formatMoney(row.amount) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('claim.submittedAt')" min-width="150">
            <template #default="{ row }">
              <span class="mono-label tnum">{{ formatWhen(row.createdAt) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('claim.tableStatus')" min-width="140">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)" effect="light" round>{{ statusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  claimsState,
  loadBudget,
  loadClaims,
  onExternalDataChange
} from '../utils/cloudStore'
import { getEmployee } from '../utils/session'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'

/**
 * Personal spending summary for the signed-in employee (STAFF workspace).
 *
 * Reads the shared claim ledger through cloudStore, so for a Staff account it is
 * already scoped to their own claims — no extra backend call and no new endpoint.
 * Purely presentational: aggregates what the existing APIs already return.
 */

const router = useRouter()
const employee = getEmployee()

const CATEGORY_ORDER = ['TRAVEL', 'HOTEL', 'CLIENT_MEAL', 'EQUIPMENT']
const CAT_COLORS = {
  TRAVEL: '#4f46e5',
  HOTEL: '#7c3aed',
  CLIENT_MEAL: '#0ea5e9',
  EQUIPMENT: '#f59e0b'
}
const CAT_LABEL_KEYS = {
  TRAVEL: 'dash.catTravel',
  HOTEL: 'dash.catHotel',
  CLIENT_MEAL: 'dash.catMeal',
  EQUIPMENT: 'dash.catEquipment'
}

const claims = computed(() => claimsState.list)
const loading = ref(false)
const limit = computed(() => employee?.singleLimit)

// 'PENDING_REVIEW' is handled as a legacy alias of 'PENDING'.
function isPending(status) {
  return status === 'PENDING' || status === 'PENDING_REVIEW'
}

function categoryLabel(code) {
  return CAT_LABEL_KEYS[code] ? t(CAT_LABEL_KEYS[code]) : code
}

function sumAmount(list) {
  return list.reduce((acc, c) => acc + (Number(c.amount) || 0), 0)
}

const submittedTotal = computed(() => sumAmount(claims.value))
const approvedTotal = computed(() => sumAmount(claims.value.filter((c) => c.status === 'APPROVED')))
const pendingTotal = computed(() => sumAmount(claims.value.filter((c) => isPending(c.status))))
const rejectedTotal = computed(() => sumAmount(claims.value.filter((c) => c.status === 'REJECTED')))
const averageClaim = computed(() => (claims.value.length ? submittedTotal.value / claims.value.length : 0))

const kpis = computed(() => [
  { key: 'submitted', label: t('mySpend.kpiSubmitted'), value: formatMoney(submittedTotal.value), foot: t('mySpend.kpiCount') + ' · ' + claims.value.length, accent: 'is-blue' },
  { key: 'approved', label: t('mySpend.kpiApproved'), value: formatMoney(approvedTotal.value), foot: t('claim.statusApproved'), accent: 'is-green' },
  { key: 'pending', label: t('mySpend.kpiPending'), value: formatMoney(pendingTotal.value), foot: t('claim.statusPending'), accent: 'is-amber' },
  { key: 'rejected', label: t('mySpend.kpiRejected'), value: formatMoney(rejectedTotal.value), foot: t('claim.statusRejected'), accent: 'is-red' },
  { key: 'average', label: t('mySpend.kpiAvg'), value: formatMoney(averageClaim.value), foot: t('mySpend.allowance'), accent: 'is-violet' }
])

const hasSpend = computed(() => submittedTotal.value > 0)

const categoryRows = computed(() => {
  const total = submittedTotal.value || 1
  return CATEGORY_ORDER.map((code) => {
    const amount = sumAmount(claims.value.filter((c) => c.category === code))
    return {
      code,
      label: categoryLabel(code),
      color: CAT_COLORS[code],
      amount,
      pct: Math.round((amount / total) * 100)
    }
  })
})

const STATUS_META = [
  { key: 'approved', label: 'claim.statusApproved', type: 'success', match: (s) => s === 'APPROVED' },
  { key: 'pending', label: 'claim.statusPending', type: 'warning', match: (s) => isPending(s) },
  { key: 'rejected', label: 'claim.statusRejected', type: 'danger', match: (s) => s === 'REJECTED' },
  { key: 'cancelled', label: 'claim.statusCancelled', type: 'info', match: (s) => s === 'CANCELLED' }
]

const statusRows = computed(() =>
  STATUS_META.map((meta) => {
    const rows = claims.value.filter((c) => meta.match(c.status))
    return { key: meta.key, label: t(meta.label), type: meta.type, count: rows.length, amount: sumAmount(rows) }
  })
)

const recent = computed(() => {
  const list = [...claims.value]
  list.sort((a, b) => new Date(b.createdAt || 0) - new Date(a.createdAt || 0))
  return list.slice(0, 6)
})

function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

function formatWhen(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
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
      return status || '—'
  }
}

function goClaims() {
  router.push('/claims')
}

let unsubscribe = null

async function refresh() {
  loading.value = true
  try {
    await Promise.all([loadBudget(), loadClaims()])
  } catch {
    /* the shared store keeps the last good data; the table stays usable */
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  refresh()
  // Keep in sync when a claim is submitted / cancelled on another route or tab.
  unsubscribe = onExternalDataChange(refresh)
})

onUnmounted(() => {
  if (unsubscribe) unsubscribe()
})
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

.limit-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 14px;
  border-radius: 999px;
  background: var(--ec-cobalt-soft);
  border: 1px solid rgba(79, 70, 229, 0.22);
}

.limit-chip b {
  font-size: 13px;
  font-weight: 600;
  color: var(--ec-cobalt-strong);
}

/* ---------- KPI strip ---------- */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(196px, 1fr));
  gap: 16px;
}

.kpi {
  display: flex;
  flex-direction: column;
  gap: 7px;
  min-width: 0;
}

.kpi-label {
  font-size: 10px;
}

.kpi-value {
  font-size: clamp(19px, 1.4vw + 11px, 25px);
  font-weight: 600;
  letter-spacing: -0.02em;
  color: var(--ec-text);
}

.kpi-value.is-blue {
  color: var(--ec-cobalt-bright);
}

.kpi-value.is-green {
  color: #059669;
}

.kpi-value.is-amber {
  color: #d97706;
}

.kpi-value.is-red {
  color: #dc2626;
}

.kpi-value.is-violet {
  color: #7c3aed;
}

.kpi-foot {
  font-size: 11px;
  color: var(--ec-text-faint);
}

/* ---------- category mix ---------- */
.cat-list {
  display: flex;
  flex-direction: column;
  gap: 13px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.cat-row {
  display: grid;
  grid-template-columns: 10px minmax(84px, 1fr) minmax(90px, 2fr) auto auto;
  align-items: center;
  gap: 12px;
  font-size: 12.5px;
}

.cat-dot {
  width: 10px;
  height: 10px;
  border-radius: 999px;
}

.cat-name {
  color: var(--ec-text-dim);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cat-bar {
  height: 7px;
  border-radius: 999px;
  background: rgba(79, 70, 229, 0.1);
  overflow: hidden;
}

.cat-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  transition: width 0.6s var(--ec-ease-out);
}

.cat-amt {
  font-size: 12px;
  font-weight: 600;
  color: var(--ec-text);
}

.cat-pct {
  font-size: 11px;
  color: var(--ec-text-faint);
  min-width: 34px;
  text-align: end;
}

/* ---------- status breakdown ---------- */
.status-list {
  display: flex;
  flex-direction: column;
  gap: 11px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.status-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.status-amount {
  margin-inline-start: auto;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ec-text);
}

.status-count {
  min-width: 30px;
  text-align: end;
  font-size: 11px;
  color: var(--ec-text-faint);
}

/* ---------- empty ---------- */
.empty {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 22px 4px;
  color: var(--ec-text-faint);
}

.empty b {
  font-size: 13.5px;
  color: var(--ec-text-dim);
}

.empty span {
  font-size: 12px;
}

@media (max-width: 640px) {
  .cat-row {
    grid-template-columns: 10px 1fr auto auto;
  }

  .cat-bar {
    display: none;
  }
}
</style>
