<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('comp.title') }}</h1>
        <p class="page-sub">{{ t('comp.subtitle') }}</p>
      </div>
      <div class="head-tools">
        <el-select v-model="actorFilter" size="default" class="tool-select" :aria-label="t('comp.filterActor')">
          <el-option :label="t('common.all')" value="ALL" />
          <el-option v-for="a in actors" :key="a" :label="a" :value="a" />
        </el-select>
        <el-select v-model="resultFilter" size="default" class="tool-select" :aria-label="t('comp.filterResult')">
          <el-option :label="t('common.all')" value="ALL" />
          <el-option :label="t('comp.resOk')" value="ok" />
          <el-option :label="t('comp.resFlag')" value="flag" />
          <el-option :label="t('comp.resBlocked')" value="blocked" />
        </el-select>
      </div>
    </div>

    <!-- policy checks -->
    <section class="check-grid">
      <article v-for="chk in checks" :key="chk.id" v-reveal class="tile check-card">
        <span class="card-arrow corner" aria-hidden="true">↗</span>
        <div class="check-head">
          <span class="check-title">{{ chk.title }}</span>
          <el-tag :type="statusType(chk.status)" effect="light" round>{{ statusLabel(chk.status) }}</el-tag>
        </div>
        <p class="check-hint">{{ chk.hint }}</p>
        <b class="check-count tnum">{{ chk.count.toLocaleString('en-US') }}</b>
      </article>
    </section>

    <!-- audit log -->
    <section class="bento mt">
      <div v-reveal class="tile span-12 no-lift">
        <h2 class="tile-title">{{ t('comp.auditTitle') }}</h2>
        <el-table :data="filteredLog" style="width: 100%" :empty-text="t('common.noData')">
          <el-table-column :label="t('comp.thActor')" prop="actor" min-width="150" />
          <el-table-column :label="t('comp.thAction')" min-width="180">
            <template #default="{ row }">{{ actionLabel(row.action) }}</template>
          </el-table-column>
          <el-table-column :label="t('comp.thEntity')" min-width="190">
            <template #default="{ row }">
              <span class="entity mono-label">{{ row.entity }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('comp.thWhen')" prop="when" min-width="170" />
          <el-table-column :label="t('comp.thResult')" align="right" min-width="130">
            <template #default="{ row }">
              <el-tag :type="resultType(row.result)" effect="light" round>{{ resultLabel(row.result) }}</el-tag>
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
 * Compliance, policy and audit trail.
 *
 * Policy checks and audit entries are mock data modelled on the claim +
 * employee domains (actor, action, entity, result).
 * // TODO: source the audit trail from the services once audit endpoints exist
 * // (service-claim / service-employee audit logs) exposed via the gateway.
 */

const actorFilter = ref('ALL')
const resultFilter = ref('ALL')

const checks = computed(() => [
  { id: 'receipt', title: t('comp.chkReceipt'), hint: t('comp.chkReceiptHint'), status: 'passing', count: 1284 },
  { id: 'category', title: t('comp.chkCategory'), hint: t('comp.chkCategoryHint'), status: 'warnings', count: 12 },
  { id: 'duplicate', title: t('comp.chkDuplicate'), hint: t('comp.chkDuplicateHint'), status: 'failing', count: 3 },
  { id: 'exception', title: t('comp.chkException'), hint: t('comp.chkExceptionHint'), status: 'warnings', count: 7 }
])

const LOG_SOURCE = [
  { id: 'L-9001', actor: 'L. Chen', action: 'submit', entity: 'CLM202612090014', when: '2026-12-09 14:02', result: 'ok' },
  { id: 'L-9002', actor: 'K. Ibrahim', action: 'approve', entity: 'CLM202612090011', when: '2026-12-09 11:37', result: 'ok' },
  { id: 'L-9003', actor: 'M. Novak', action: 'reject', entity: 'CLM202612090008', when: '2026-12-09 10:15', result: 'flag' },
  { id: 'L-9004', actor: 'A. Rahman', action: 'submit', entity: 'CLM202612080021', when: '2026-12-08 17:48', result: 'blocked' },
  { id: 'L-9005', actor: 'S. Patel', action: 'policy', entity: 'POLICY-RECEIPT', when: '2026-12-08 09:10', result: 'ok' },
  { id: 'L-9006', actor: 'K. Ibrahim', action: 'budget', entity: 'FY2026-Q4 · Marketing', when: '2026-12-07 16:22', result: 'ok' },
  { id: 'L-9007', actor: 'L. Chen', action: 'role', entity: 'EMP0042', when: '2026-12-07 13:05', result: 'flag' },
  { id: 'L-9008', actor: 'M. Novak', action: 'submit', entity: 'CLM202612060019', when: '2026-12-06 15:41', result: 'ok' }
]

const ACT_KEYS = {
  submit: 'comp.actSubmit',
  approve: 'comp.actApprove',
  reject: 'comp.actReject',
  policy: 'comp.actPolicy',
  role: 'comp.actRole',
  budget: 'comp.actBudget'
}

const RES_TYPE = { ok: 'success', flag: 'warning', blocked: 'danger' }
const RES_KEYS = { ok: 'comp.resOk', flag: 'comp.resFlag', blocked: 'comp.resBlocked' }
const CHECK_TYPE = { passing: 'success', warnings: 'warning', failing: 'danger' }
const CHECK_KEYS = { passing: 'comp.passing', warnings: 'comp.warnings', failing: 'comp.failing' }

const actors = computed(() => [...new Set(LOG_SOURCE.map((l) => l.actor))])

const filteredLog = computed(() =>
  LOG_SOURCE.filter(
    (l) =>
      (actorFilter.value === 'ALL' || l.actor === actorFilter.value) &&
      (resultFilter.value === 'ALL' || l.result === resultFilter.value)
  )
)

function statusType(status) {
  return CHECK_TYPE[status] || 'info'
}

function statusLabel(status) {
  return t(CHECK_KEYS[status])
}

function actionLabel(action) {
  return t(ACT_KEYS[action])
}

function resultType(result) {
  return RES_TYPE[result] || 'info'
}

function resultLabel(result) {
  return t(RES_KEYS[result])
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
  width: 172px;
}

.check-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(248px, 1fr));
  gap: 16px;
}

.check-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
}

.check-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.check-title {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ec-text);
}

.check-hint {
  margin: 0;
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

.check-count {
  font-family: var(--ec-mono);
  font-size: clamp(20px, 1.5vw + 12px, 26px);
  font-weight: 600;
  letter-spacing: -0.02em;
  color: var(--ec-text);
}

.entity {
  font-size: 10px;
  color: var(--ec-text-dim);
  letter-spacing: 0.06em;
}

@media (max-width: 640px) {
  .tool-select,
  .head-tools {
    width: 100%;
  }
}
</style>
