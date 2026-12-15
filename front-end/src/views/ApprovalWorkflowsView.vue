<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('wf.title') }}</h1>
        <p class="page-sub">{{ t('wf.subtitle') }}</p>
      </div>
      <div class="head-tools">
        <el-select v-model="tierFilter" size="default" class="tool-select" :aria-label="t('wf.filterTier')">
          <el-option :label="t('common.all')" value="ALL" />
          <el-option :label="t('wf.tier1')" :value="1" />
          <el-option :label="t('wf.tier2')" :value="2" />
          <el-option :label="t('wf.tier3')" :value="3" />
        </el-select>
        <el-button type="primary" @click="onAddRule">{{ t('wf.addRule') }}</el-button>
      </div>
    </div>

    <!-- operational KPIs -->
    <section class="kpi-grid">
      <article v-for="card in kpis" :key="card.key" v-reveal class="tile kpi-card">
        <span class="card-arrow corner" aria-hidden="true">↗</span>
        <span class="kpi-label mono-label">{{ card.label }}</span>
        <b class="kpi-value tnum" :class="card.tone">{{ card.value }}</b>
        <span class="kpi-foot">{{ card.foot }}</span>
      </article>
    </section>

    <!-- rules + escalation -->
    <section class="bento mt">
      <div v-reveal class="tile span-7 no-lift">
        <h2 class="tile-title">{{ t('wf.rulesTitle') }}</h2>
        <el-table :data="filteredRules" style="width: 100%" :empty-text="t('common.noData')">
          <el-table-column :label="t('wf.thRule')" prop="name" min-width="180" />
          <el-table-column :label="t('wf.thTier')" min-width="150">
            <template #default="{ row }">
              <span class="tier-chip mono-label">{{ tierLabel(row.tier) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('wf.thThreshold')" align="right" min-width="130">
            <template #default="{ row }">
              <span class="tnum">{{ row.threshold > 0 ? formatMoney(row.threshold) : '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('wf.thApprover')" prop="approver" min-width="150" />
          <el-table-column :label="t('wf.thSla')" align="right" min-width="100">
            <template #default="{ row }">
              <span class="tnum">{{ row.sla }}{{ t('wf.hoursShort') }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('wf.thStatus')" min-width="120">
            <template #default="{ row }">
              <el-tag :type="row.enabled ? 'success' : 'info'" effect="light" round>
                {{ row.enabled ? t('wf.enabled') : t('wf.disabled') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="t('common.actions')" align="right" min-width="180">
            <template #default="{ row }">
              <div class="row-actions">
                <el-switch v-model="row.enabled" size="small" @change="onToggle(row)" />
                <el-button link type="primary" size="small" @click="openPreview(row)">
                  {{ t('wf.preview') }}
                </el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div v-reveal="{ delay: 90 }" class="tile span-5">
        <h2 class="tile-title">{{ t('wf.escalationTitle') }}</h2>

        <div v-for="step in escalation" :key="step.id" class="esc-row">
          <div class="esc-flow">
            <span class="esc-from">{{ step.from }}</span>
            <span class="esc-arrow" aria-hidden="true">→</span>
            <span class="esc-to">{{ step.to }}</span>
          </div>
          <span class="esc-after mono-label">{{ t('wf.escalateAfter') }} {{ step.after }}{{ t('wf.hoursShort') }}</span>
        </div>
      </div>
    </section>

    <!-- SLA turnaround -->
    <section class="bento mt">
      <div v-reveal class="tile span-12">
        <h2 class="tile-title">{{ t('wf.slaTitle') }}</h2>
        <p class="tile-hint">{{ t('wf.slaHint') }}</p>

        <div class="sla-list">
          <div v-for="s in slaRows" :key="s.tier" class="sla-row">
            <span class="sla-name">{{ tierLabel(s.tier) }}</span>
            <div class="sla-bar">
              <span
                class="sla-fill"
                :class="{ 'is-breach': s.avg > s.target }"
                :style="{ width: s.pct + '%' }"
              ></span>
              <span class="sla-target" :style="{ left: s.targetPct + '%' }" aria-hidden="true"></span>
            </div>
            <span class="sla-val tnum">{{ s.avg }}{{ t('wf.hoursShort') }}</span>
            <el-tag :type="s.avg > s.target ? 'danger' : 'success'" effect="light" round>
              {{ s.avg > s.target ? t('wf.breached') : t('wf.withinSla') }}
            </el-tag>
          </div>
        </div>
      </div>
    </section>

    <!-- preview dialog -->
    <el-dialog v-model="previewVisible" :title="t('wf.previewTitle')" width="440px">
      <div v-if="previewRule" class="preview">
        <div class="preview-row">
          <span class="mono-label">{{ t('wf.thRule') }}</span>
          <b>{{ previewRule.name }}</b>
        </div>
        <div class="preview-row">
          <span class="mono-label">{{ t('wf.thTier') }}</span>
          <b>{{ tierLabel(previewRule.tier) }}</b>
        </div>
        <div class="preview-row">
          <span class="mono-label">{{ t('wf.thThreshold') }}</span>
          <b class="tnum">{{ previewRule.threshold > 0 ? formatMoney(previewRule.threshold) : '—' }}</b>
        </div>
        <div class="preview-row">
          <span class="mono-label">{{ t('wf.thApprover') }}</span>
          <b>{{ previewRule.approver }}</b>
        </div>
        <div class="preview-row">
          <span class="mono-label">{{ t('wf.thSla') }}</span>
          <b class="tnum">{{ previewRule.sla }}{{ t('wf.hoursShort') }}</b>
        </div>
      </div>
      <template #footer>
        <el-button round @click="previewVisible = false">{{ t('common.close') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'

/**
 * Approval workflow control center.
 *
 * Rule tiers, thresholds and SLA targets are realistic mock data modelled on
 * the claim approval domain.
 * // TODO: back these with the claim service once approval-rule CRUD is
 * // exposed (service-claim), e.g. GET/PUT /service-claim/claim/approval-rules
 * // routed through the API gateway, then replace `rules` with the response.
 */

const tierFilter = ref('ALL')
const previewVisible = ref(false)
const previewRule = ref(null)

const rules = ref([
  { id: 'R1', name: 'Auto-approve · small spends', tier: 1, threshold: 300, approver: 'System', sla: 1, enabled: true },
  { id: 'R2', name: 'Standard expense', tier: 1, threshold: 0, approver: 'Line manager', sla: 24, enabled: true },
  { id: 'R3', name: 'Above manager limit', tier: 2, threshold: 2000, approver: 'Dept. head', sla: 48, enabled: true },
  { id: 'R4', name: 'Client entertainment', tier: 2, threshold: 5000, approver: 'Dept. head', sla: 48, enabled: false },
  { id: 'R5', name: 'High value · controller', tier: 3, threshold: 10000, approver: 'Finance controller', sla: 72, enabled: true }
])

const escalation = computed(() => [
  { id: 'E1', from: t('wf.tier1'), to: t('wf.tier2'), after: 24 },
  { id: 'E2', from: t('wf.tier2'), to: t('wf.tier3'), after: 48 },
  { id: 'E3', from: t('wf.tier3'), to: 'Executive committee', after: 72 }
])

const slaSource = [
  { tier: 1, avg: 6, target: 24 },
  { tier: 2, avg: 46, target: 48 },
  { tier: 3, avg: 88, target: 72 }
]

const filteredRules = computed(() =>
  tierFilter.value === 'ALL' ? rules.value : rules.value.filter((r) => r.tier === tierFilter.value)
)

const activeCount = computed(() => rules.value.filter((r) => r.enabled).length)

const kpis = computed(() => [
  { key: 'rules', label: t('wf.kpiRules'), value: String(activeCount.value), foot: t('wf.kpiRulesFoot') },
  { key: 'onTime', label: t('wf.kpiOnTime'), value: '92%', foot: t('wf.kpiOnTimeFoot'), tone: 'is-ok' },
  { key: 'breaches', label: t('wf.kpiBreaches'), value: '3', foot: t('wf.kpiBreachesFoot'), tone: 'is-over' },
  { key: 'queue', label: t('wf.kpiQueue'), value: '14', foot: t('wf.kpiQueueFoot') }
])

const slaRows = computed(() => {
  const max = Math.max(...slaSource.map((s) => Math.max(s.avg, s.target)), 1)
  return slaSource.map((s) => ({
    ...s,
    pct: Math.round((s.avg / max) * 100),
    targetPct: Math.round((s.target / max) * 100)
  }))
})

function tierLabel(tier) {
  return t({ 1: 'wf.tier1', 2: 'wf.tier2', 3: 'wf.tier3' }[tier])
}

function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

function onToggle(row) {
  // TODO: persist the rule state via the approval-rule API when available.
  ElMessage.success(`${t('wf.ruleUpdated')} · ${row.name}`)
}

function openPreview(row) {
  previewRule.value = row
  previewVisible.value = true
}

function onAddRule() {
  // TODO: open a rule editor and POST the new rule to the backend.
  ElMessage.info(t('wf.addRule'))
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

.row-actions {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  justify-content: flex-end;
}

.tier-chip {
  padding: 3px 9px;
  border-radius: 999px;
  color: var(--ec-cobalt-strong);
  background: var(--ec-cobalt-soft);
  border: 1px solid rgba(79, 70, 229, 0.22);
}

/* ---------- escalation ---------- */
.esc-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 13px 0;
  border-top: 1px solid var(--ec-border-soft);
}

.esc-row:first-of-type {
  border-top: none;
}

.esc-flow {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 13px;
  color: var(--ec-text);
  flex-wrap: wrap;
}

.esc-arrow {
  color: var(--ec-cobalt);
  font-weight: 700;
}

.esc-after {
  font-size: 10px;
}

/* ---------- SLA bars ---------- */
.sla-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.sla-row {
  display: grid;
  grid-template-columns: 130px minmax(0, 1fr) 64px auto;
  align-items: center;
  gap: 14px;
}

.sla-name {
  font-size: 12.5px;
  color: var(--ec-text);
}

.sla-bar {
  position: relative;
  height: 10px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.sla-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #4f46e5, #6366f1);
  transition: width 0.6s var(--ec-ease-out);
}

.sla-fill.is-breach {
  background: linear-gradient(90deg, #dc2626, #f87171);
}

.sla-target {
  position: absolute;
  top: -2px;
  bottom: -2px;
  width: 2px;
  background: var(--ec-text-faint);
  opacity: 0.6;
}

.sla-val {
  text-align: end;
  font-family: var(--ec-mono);
  font-size: 12.5px;
  color: var(--ec-text);
}

/* ---------- preview dialog ---------- */
.preview {
  display: flex;
  flex-direction: column;
}

.preview-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 0;
  border-top: 1px solid var(--ec-border-soft);
}

.preview-row:first-child {
  border-top: none;
}

.preview-row b {
  font-size: 13px;
  color: var(--ec-text);
  text-align: end;
}

@media (max-width: 640px) {
  .tool-select,
  .head-tools {
    width: 100%;
  }

  .sla-row {
    grid-template-columns: 1fr;
    gap: 8px;
  }

  .sla-val {
    text-align: start;
  }
}
</style>
