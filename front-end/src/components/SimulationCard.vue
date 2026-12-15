<template>
  <!-- Presentational view of one BudgetSimulationView. Reused by the dashboard
       What-If simulator and by the in-chat WHAT_IF_SIMULATOR card. -->
  <div class="sim-card" :class="[accentClass, { 'is-compact': compact }]">
    <span class="sim-glow" aria-hidden="true"></span>

    <header class="sim-head">
      <span class="sim-status">
        <span class="sim-dot" aria-hidden="true"></span>
        {{ statusLabel }}
      </span>
      <span class="sim-scenario">{{ scenarioLabel }}</span>
    </header>

    <!-- budget runway: current fill + projected delta -->
    <div class="sim-runway">
      <div
        class="sim-runway-track"
        role="progressbar"
        :aria-valuenow="afterPct"
        aria-valuemin="0"
        aria-valuemax="100"
      >
        <span class="sim-runway-fill" :style="{ width: beforePct + '%' }"></span>
        <span class="sim-runway-delta" :style="{ left: beforePct + '%', width: deltaPct + '%' }"></span>
      </div>
      <div class="sim-runway-legend">
        <span class="mono-label">{{ t('dash.simCurrent') }} {{ beforeLabelPct }}%</span>
        <span class="mono-label">{{ t('dash.simProjected') }} {{ afterLabelPct }}%</span>
      </div>
    </div>

    <!-- before → after metrics -->
    <div class="sim-metrics">
      <div class="sim-metric">
        <span class="mono-label">{{ t('dash.simUsed') }}</span>
        <span class="sim-flow">
          <b class="tnum">{{ fmt(simulation.currentUsed) }}</b>
          <span class="sim-arrow" aria-hidden="true">→</span>
          <b class="tnum sim-after">{{ fmt(simulation.projectedUsed) }}</b>
        </span>
      </div>
      <div class="sim-metric">
        <span class="mono-label">{{ t('dash.simRemaining') }}</span>
        <span class="sim-flow">
          <b class="tnum">{{ fmt(simulation.currentRemaining) }}</b>
          <span class="sim-arrow" aria-hidden="true">→</span>
          <b class="tnum sim-after" :class="{ 'is-negative': isNegative }">
            {{ fmt(simulation.projectedRemaining) }}
          </b>
        </span>
      </div>
    </div>

    <div class="sim-checks">
      <span class="sim-check" :class="simulation.withinSingleClaimLimit ? 'is-ok' : 'is-bad'">
        {{ simulation.withinSingleClaimLimit ? t('dash.simWithinLimit') : t('dash.simOverLimit') }}
        <b class="tnum">{{ fmt(simulation.singleClaimLimit) }}</b>
      </span>
      <span class="sim-check" :class="simulation.withinBudget ? 'is-ok' : 'is-bad'">
        {{ simulation.withinBudget ? t('dash.simWithinBudget') : t('dash.simOverBudget') }}
      </span>
    </div>

    <p class="sim-explain">{{ simulation.explanation }}</p>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { t } from '../utils/i18n'

const props = defineProps({
  simulation: { type: Object, required: true },
  /** Compact mode trims spacing for the in-chat card. */
  compact: { type: Boolean, default: false }
})

const STATUS_KEYS = {
  SAFE: 'dash.simSafe',
  WARNING: 'dash.simWarning',
  EXCEEDS_LIMIT: 'dash.simExceeds'
}

function num(value) {
  const n = Number(value)
  return Number.isNaN(n) ? 0 : n
}

function fmt(value) {
  return `${num(value).toLocaleString('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })} CNY`
}

const accentClass = computed(() => `is-${String(props.simulation?.status || 'SAFE').toLowerCase()}`)

const statusLabel = computed(() => t(STATUS_KEYS[props.simulation?.status] || 'dash.simSafe'))

const scenarioLabel = computed(() => {
  const sim = props.simulation || {}
  const label = sim.category ? `${sim.category} · ` : ''
  return `${label}${fmt(sim.amount)}`
})

const isNegative = computed(() => num(props.simulation?.projectedRemaining) < 0)

// Utilisation percentages. The runway BAR is clamped to 0–100 so it can never
// clip or overflow the track; the legend LABEL shows the true, uncapped value so
// an over-budget scenario reads e.g. 101% instead of a misleading 100%.
const rawBeforePct = computed(() => {
  const total = num(props.simulation?.currentBudgetTotal)
  return total > 0 ? Math.round((num(props.simulation.currentUsed) / total) * 100) : 0
})

const rawAfterPct = computed(() => {
  const total = num(props.simulation?.currentBudgetTotal)
  if (total > 0) {
    return Math.round((num(props.simulation?.projectedUsed) / total) * 100)
  }
  // Allocation missing/zero → trust the backend's figure (0 when unknown).
  return num(props.simulation?.projectedBurnPercent)
})

// Bar geometry (visual): clamped so the fill/delta never leave the track.
const beforePct = computed(() => Math.max(0, Math.min(100, rawBeforePct.value)))
const afterPct = computed(() => Math.max(0, Math.min(100, rawAfterPct.value)))
const deltaPct = computed(() => Math.max(0, afterPct.value - beforePct.value))

// Legend values (true): uncapped, never negative.
const beforeLabelPct = computed(() => Math.max(0, rawBeforePct.value))
const afterLabelPct = computed(() => Math.max(0, rawAfterPct.value))
</script>

<style scoped>
.sim-card {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  overflow: hidden;
  border-radius: 14px;
  background: var(--ec-surface, #ffffff);
  border: 1px solid var(--ec-border, #e5e7eb);
  box-shadow: 0 10px 30px -18px rgba(15, 23, 42, 0.35);
}

.sim-card.is-compact {
  gap: 9px;
  padding: 12px;
  border-radius: 12px;
}

/* glowing status accent */
.sim-glow {
  position: absolute;
  inset: -1px -1px auto -1px;
  height: 3px;
  border-radius: 14px 14px 0 0;
}

.sim-card.is-safe .sim-glow {
  background: linear-gradient(90deg, #34d399, #10b981);
  box-shadow: 0 0 18px rgba(16, 185, 129, 0.6);
}
.sim-card.is-warning .sim-glow {
  background: linear-gradient(90deg, #fbbf24, #f59e0b);
  box-shadow: 0 0 18px rgba(245, 158, 11, 0.6);
}
.sim-card.is-exceeds_limit .sim-glow {
  background: linear-gradient(90deg, #fb7185, #ef4444);
  box-shadow: 0 0 18px rgba(239, 68, 68, 0.6);
}

.sim-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.sim-status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  font-family: var(--ec-mono, ui-monospace, monospace);
}

.sim-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: currentColor;
  box-shadow: 0 0 0 3px color-mix(in srgb, currentColor 22%, transparent);
}

.sim-card.is-safe .sim-status {
  color: #047857;
  background: rgba(16, 185, 129, 0.14);
}
.sim-card.is-warning .sim-status {
  color: #b45309;
  background: rgba(245, 158, 11, 0.16);
}
.sim-card.is-exceeds_limit .sim-status {
  color: #b91c1c;
  background: rgba(239, 68, 68, 0.14);
}

.sim-scenario {
  font-size: 12px;
  font-weight: 600;
  color: var(--ec-text, #0f172a);
  font-variant-numeric: tabular-nums;
}

.sim-runway {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.sim-runway-track {
  position: relative;
  height: 12px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--ec-surface-muted, #f1f5f9);
  border: 1px solid var(--ec-border, #e5e7eb);
}

.sim-runway-fill,
.sim-runway-delta {
  position: absolute;
  top: 0;
  bottom: 0;
  transition: width 0.55s cubic-bezier(0.22, 1, 0.36, 1), left 0.55s cubic-bezier(0.22, 1, 0.36, 1);
}

.sim-card.is-safe .sim-runway-fill {
  background: linear-gradient(90deg, #60a5fa, #3b82f6);
}
.sim-card.is-warning .sim-runway-fill {
  background: linear-gradient(90deg, #60a5fa, #3b82f6);
}
.sim-card.is-exceeds_limit .sim-runway-fill {
  background: linear-gradient(90deg, #60a5fa, #3b82f6);
}

.sim-card.is-safe .sim-runway-delta {
  background: linear-gradient(90deg, #34d399, #10b981);
}
.sim-card.is-warning .sim-runway-delta {
  background: linear-gradient(90deg, #fbbf24, #f59e0b);
}
.sim-card.is-exceeds_limit .sim-runway-delta {
  background: linear-gradient(90deg, #fb7185, #ef4444);
}

.sim-runway-legend {
  display: flex;
  justify-content: space-between;
  font-size: 10px;
  color: var(--ec-text-faint, #94a3b8);
}

.sim-metrics {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.sim-metric {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.sim-metric .mono-label {
  font-size: 10px;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  color: var(--ec-text-faint, #94a3b8);
}

.sim-flow {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--ec-text-dim, #475569);
  font-variant-numeric: tabular-nums;
}

.sim-flow .sim-after {
  color: var(--ec-text, #0f172a);
  font-weight: 700;
}

.sim-flow .sim-after.is-negative {
  color: #dc2626;
}

.sim-arrow {
  color: var(--ec-text-faint, #94a3b8);
  font-size: 11px;
}

.sim-checks {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.sim-check {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 600;
  border: 1px solid transparent;
}

.sim-check b {
  font-variant-numeric: tabular-nums;
}

.sim-check.is-ok {
  color: #047857;
  background: rgba(16, 185, 129, 0.1);
  border-color: rgba(16, 185, 129, 0.3);
}
.sim-check.is-bad {
  color: #b91c1c;
  background: rgba(239, 68, 68, 0.1);
  border-color: rgba(239, 68, 68, 0.3);
}

.sim-explain {
  margin: 0;
  font-size: 11.5px;
  line-height: 1.55;
  color: var(--ec-text-dim, #475569);
}
</style>
