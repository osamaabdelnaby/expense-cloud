<template>
  <!-- Interactive Receipt Scanner: drop a receipt (or pick a sample) to extract
       structured claim fields, then autofill the form / check the budget impact.
       Entirely client-side — no backend call is required to extract fields. -->
  <section class="scan">
    <header class="scan-head">
      <div>
        <h2 class="scan-title">{{ t('scan.title') }}</h2>
        <p class="scan-sub">{{ t('scan.subtitle') }}</p>
      </div>
    </header>

    <input
      ref="fileInput"
      type="file"
      class="scan-file"
      accept="image/*,.txt,.csv,.md,.json,.log,.eml"
      @change="onPick"
    />

    <div
      class="scan-drop"
      :class="{ 'is-drag': dragging, 'is-busy': phase === 'scanning' }"
      role="button"
      tabindex="0"
      @click="openPicker"
      @keydown.enter.prevent="openPicker"
      @keydown.space.prevent="openPicker"
      @dragover.prevent="onDragOver"
      @dragleave.prevent="onDragLeave"
      @drop.prevent="onDrop"
    >
      <span class="scan-drop-icon" aria-hidden="true">⇩</span>
      <span class="scan-drop-title">{{ t('scan.dropTitle') }}</span>
      <span class="scan-drop-hint">{{ t('scan.dropHint') }}</span>
      <span class="scan-drop-or">{{ t('scan.orPick') }}</span>
    </div>

    <div class="scan-samples">
      <span class="mono-label">{{ t('scan.samples') }}</span>
      <div class="scan-chips">
        <button
          v-for="preset in SAMPLE_RECEIPTS"
          :key="preset.id"
          type="button"
          class="scan-chip"
          :disabled="phase === 'scanning'"
          @click="usePreset(preset)"
        >
          {{ t(preset.labelKey) }}
        </button>
      </div>
    </div>

    <!-- multi-step scanning progress (+ live OCR progress) -->
    <transition name="fade-slide">
      <div v-if="phase === 'scanning'" class="scan-live">
        <ol class="scan-steps">
          <li
            v-for="(step, i) in scanSteps"
            :key="i"
            class="scan-step"
            :class="{ 'is-done': i < stepIndex, 'is-active': i === stepIndex }"
          >
            <span class="scan-step-dot" aria-hidden="true"></span>
            <span class="scan-step-text">{{ step }}</span>
          </li>
        </ol>

        <div v-if="ocrActive" class="scan-progress" role="status" aria-live="polite">
          <div class="scan-progress-track">
            <div class="scan-progress-fill" :style="{ width: ocrFill + '%' }"></div>
          </div>
          <span class="scan-progress-label">
            {{ t('scan.ocrProgress', { percent: ocrPercent }) }}
          </span>
        </div>
      </div>
    </transition>

    <!-- extracted fields -->
    <transition name="fade-slide">
      <div v-if="phase === 'done' && result" class="scan-result">
        <div class="scan-result-head">
          <div class="scan-tags">
            <span class="scan-badge" :class="sourceClass">{{ sourceLabel }}</span>
            <span class="scan-badge is-conf" :class="`is-${result.confidence}`">
              {{ confidenceLabel }}
            </span>
          </div>
          <button type="button" class="scan-reset" @click="reset">{{ t('scan.rescan') }}</button>
        </div>

        <p v-if="noticeText" class="scan-note" :class="{ 'is-warn': !!result.note }">
          {{ noticeText }}
        </p>

        <div class="scan-fields">
          <div class="scan-field">
            <span class="mono-label">{{ t('scan.merchant') }}</span>
            <b>{{ result.merchant || t('scan.notDetected') }}</b>
          </div>
          <div class="scan-field">
            <span class="mono-label">{{ t('scan.date') }}</span>
            <b class="tnum">{{ result.date || t('scan.notDetected') }}</b>
          </div>
          <div class="scan-field">
            <span class="mono-label">{{ t('scan.amount') }}</span>
            <b class="tnum">
              {{ result.amount > 0 ? fmtMoney(result.amount, result.currency) : t('scan.notDetected') }}
            </b>
          </div>
          <div class="scan-field">
            <span class="mono-label">{{ t('scan.currency') }}</span>
            <b>{{ result.currency }}</b>
          </div>
          <div class="scan-field">
            <span class="mono-label">{{ t('scan.category') }}</span>
            <b>{{ result.category ? categoryLabel(result.category) : t('scan.notDetected') }}</b>
          </div>
        </div>

        <p v-if="currencyNote" class="scan-note">{{ currencyNote }}</p>

        <div class="scan-actions">
          <el-button
            type="primary"
            round
            size="small"
            :disabled="!hasAny"
            @click="applyToForm"
          >
            {{ t('scan.autofill') }}
          </el-button>
          <el-button
            round
            size="small"
            :loading="budgetLoading"
            :disabled="!hasAmount"
            @click="checkBudget"
          >
            {{ t('scan.checkBudget') }}
          </el-button>
        </div>

        <transition name="fade-slide">
          <div v-if="budgetView" class="scan-impact">
            <div class="scan-impact-head">
              <span class="mono-label">{{ t('scan.budgetTitle') }}</span>
              <span class="scan-impact-hint">{{ budgetHint }}</span>
            </div>
            <SimulationCard :simulation="budgetView" compact />
          </div>
        </transition>
      </div>
    </transition>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import SimulationCard from './SimulationCard.vue'
import { simulateBudget } from '../api/assistant'
import {
  budgetMeta,
  budgetState,
  claimsState,
  loadBudget,
  loadClaims
} from '../utils/cloudStore'
import { buildSpendContext, simulateLocally } from '../utils/spendAssistant'
import {
  RECEIPT_DESCRIPTIONS,
  SAMPLE_RECEIPTS,
  parseReceiptFile,
  parseReceiptImage,
  parseReceiptText
} from '../utils/receiptScan'
import { recognizeReceiptImage } from '../utils/receiptOcr'
import { getEmployee } from '../utils/session'
import { t } from '../utils/i18n'

const emit = defineEmits(['apply'])

const employee = getEmployee()

const CATEGORY_KEYS = {
  TRAVEL: 'dash.catTravel',
  HOTEL: 'dash.catHotel',
  CLIENT_MEAL: 'dash.catMeal',
  EQUIPMENT: 'dash.catEquipment'
}

function categoryLabel(code) {
  return CATEGORY_KEYS[code] ? t(CATEGORY_KEYS[code]) : code || ''
}

function fmtMoney(value, currency = 'CNY') {
  return `${Number(value).toLocaleString('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })} ${currency || 'CNY'}`
}

const fileInput = ref()
const dragging = ref(false)
const phase = ref('idle') // idle | scanning | done
const stepIndex = ref(0)
const result = ref(null)
const ocrActive = ref(false)
const ocrProgress = ref(0) // 0..1 while tesseract recognizes text

const budgetView = ref(null)
const budgetLoading = ref(false)

const SCAN_STEP_KEYS = ['scan.scanning', 'scan.stepExtract', 'scan.stepMap']
const SCAN_STEP_KEYS_OCR = ['scan.stepOcr', 'scan.stepExtract', 'scan.stepMap']
const scanSteps = computed(() =>
  (ocrActive.value ? SCAN_STEP_KEYS_OCR : SCAN_STEP_KEYS).map((key) => t(key))
)
const ocrPercent = computed(() => Math.round(ocrProgress.value * 100))
// Keep a small minimum so the bar reads as active during worker warm-up.
const ocrFill = computed(() => Math.max(6, Math.min(100, ocrPercent.value)))

const hasAny = computed(() => {
  const r = result.value
  return !!r && (!!r.merchant || !!r.date || r.amount > 0 || !!r.category)
})
const hasAmount = computed(() => Number(result.value?.amount) > 0)

const sourceLabel = computed(() => {
  const source = result.value?.source
  if (source === 'PRESET') return t('scan.srcPreset')
  return t('scan.srcOcr')
})
const sourceClass = computed(() =>
  result.value?.source === 'PRESET' ? 'is-preset' : 'is-ocr'
)
const confidenceLabel = computed(() => {
  const map = { high: 'scan.confHigh', medium: 'scan.confMedium', low: 'scan.confLow' }
  return t(map[result.value?.confidence] || 'scan.confLow')
})
const noticeText = computed(() => {
  const note = result.value?.note
  if (note === 'fallbackImage') return t('scan.fallbackImage')
  if (note === 'fallbackOcr') return t('scan.fallbackOcr')
  if (note === 'fallbackEmpty') return t('scan.fallbackEmpty')
  return ''
})
// Flag a detected currency that differs from the CNY the claim is recorded in,
// so the amount label (shown in the detected currency) can never read as a
// contradiction of the form's CNY amounts.
const currencyNote = computed(() => {
  const currency = result.value?.currency
  if (currency && currency !== 'CNY') return t('scan.currencyNote', { currency })
  return ''
})
const budgetHint = computed(() =>
  budgetMeta.loaded ? t('scan.budgetHint') : t('scan.needBudget')
)

function wait(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

/** Run the multi-step animation, then resolve the extractor's result. */
async function runScan(extractor, { ocr = false } = {}) {
  phase.value = 'scanning'
  result.value = null
  budgetView.value = null
  ocrActive.value = ocr
  ocrProgress.value = 0
  stepIndex.value = 0

  let parsed = null
  let settled = false
  const task = (async () => {
    try {
      parsed = await extractor((progress) => {
        ocrProgress.value = typeof progress === 'number' ? progress : 0
      })
    } catch {
      ElMessage.error(t('scan.error'))
    } finally {
      settled = true
    }
  })()

  for (let i = 0; i < SCAN_STEP_KEYS.length; i += 1) {
    stepIndex.value = i
    if (i === 0 && ocr) {
      // Hold the "recognizing text" step until OCR is underway (or the task
      // settles), capped so the animation continues even if OCR stalls.
      const startedAt = Date.now()
      while (!settled && ocrProgress.value < 0.5 && Date.now() - startedAt < 8000) {
        await wait(120)
      }
    } else {
      await wait(440)
    }
  }
  await task

  stepIndex.value = SCAN_STEP_KEYS.length
  result.value = parsed
  phase.value = 'done'
  ocrActive.value = false
}

function openPicker() {
  if (phase.value === 'scanning') return
  fileInput.value?.click()
}

function onDragOver() {
  dragging.value = true
}
function onDragLeave() {
  dragging.value = false
}
function onDrop(event) {
  dragging.value = false
  const file = event.dataTransfer?.files?.[0]
  if (file) handleFile(file)
}
function onPick(event) {
  const file = event.target.files?.[0]
  if (file) handleFile(file)
  event.target.value = ''
}

async function handleFile(file) {
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.error(t('scan.tooLarge'))
    return
  }
  const type = file.type || ''
  const name = file.name || ''
  const isImage = /^image\//.test(type) || /\.(jpe?g|png|webp)$/i.test(name)
  const isText = /^text\//.test(type) || /\.(txt|csv|md|json|log|eml|text)$/i.test(name)

  if (isImage) {
    await runScan((report) => scanImage(file, name, report), { ocr: true })
    return
  }
  if (isText) {
    await runScan(() => parseReceiptFile(file))
    return
  }
  ElMessage.error(t('scan.unsupported'))
}

/**
 * OCR an image receipt, then run the recognized text through the same smart
 * extraction used for text files. Degrades to a filename hint + manual-review
 * notice when OCR is unavailable (offline / blocked) or reads nothing reliable.
 */
async function scanImage(file, name, report) {
  let text = ''
  try {
    text = await recognizeReceiptImage(file, report)
  } catch {
    const fallback = parseReceiptImage(name)
    fallback.note = 'fallbackImage'
    return fallback
  }

  const trimmed = String(text || '').trim()
  if (!trimmed) {
    const fallback = parseReceiptImage(name)
    fallback.note = 'fallbackOcr'
    return fallback
  }

  const parsed = parseReceiptText(trimmed, { filename: name })
  // A receipt must identify a merchant. Without one, the recognized text is
  // likely not a receipt (blurry photo, document, …) — enter manual-review mode
  // and drop any stray number so we never present a fabricated amount.
  if (!parsed.merchant) {
    parsed.note = 'fallbackOcr'
    parsed.confidence = 'low'
    parsed.amount = 0
    parsed.found = []
    parsed.missing = ['merchant', 'date', 'amount']
  }
  return parsed
}

async function usePreset(preset) {
  await runScan(async () => ({
    merchant: preset.merchant,
    date: preset.date,
    amount: preset.amount,
    currency: preset.currency || 'CNY',
    category: preset.category,
    source: 'PRESET',
    confidence: 'high',
    found: ['merchant', 'date', 'amount', 'category'],
    missing: [],
    note: ''
  }))
}

function reset() {
  phase.value = 'idle'
  stepIndex.value = 0
  result.value = null
  budgetView.value = null
  dragging.value = false
  ocrActive.value = false
  ocrProgress.value = 0
}

function applyToForm() {
  const r = result.value
  if (!r) return
  emit('apply', {
    merchant: r.merchant || '',
    date: r.date || '',
    amount: r.amount > 0 ? r.amount : 0,
    currency: r.currency || 'CNY',
    category: r.category || '',
    description: RECEIPT_DESCRIPTIONS[r.category] || ''
  })
}

/** Map a claim category to the simulator's scenario label. */
function simCategory(code) {
  if (code === 'CLIENT_MEAL') return 'Meals'
  if (code === 'EQUIPMENT') return 'Equipment'
  return 'Travel'
}

async function checkBudget() {
  const amount = Number(result.value?.amount) || 0
  if (!(amount > 0)) return
  const category = simCategory(result.value?.category)
  budgetLoading.value = true
  try {
    budgetView.value = await simulateBudget({ amount, category })
  } catch {
    // Endpoint unreachable — mirror the projection locally (same read-only maths).
    const ctx = buildSpendContext({
      employee,
      budget: budgetMeta.loaded ? budgetState : null,
      claims: claimsState.list
    })
    const local = simulateLocally(`what if I spend ${amount} on ${category}`, ctx)
    budgetView.value = local.card?.simulation || null
    if (!budgetView.value) ElMessage.error(t('scan.error'))
  } finally {
    budgetLoading.value = false
  }
}

onMounted(async () => {
  try {
    if (!budgetMeta.loaded) await loadBudget()
  } catch {
    /* provider down — the impact check degrades to single-claim-limit checks */
  }
  try {
    if (!claimsState.list.length) await loadClaims()
  } catch {
    /* provider down — claim count falls back to zero */
  }
})
</script>

<style scoped>
.scan {
  padding: 18px;
  border-radius: 16px;
  background: var(--ec-surface, #ffffff);
  border: 1px solid var(--ec-border, #e5e7eb);
  box-shadow: var(--ec-shadow-lg, 0 20px 40px -24px rgba(15, 23, 42, 0.4));
}

.scan-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 14px;
}

.scan-title {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--ec-text, #0f172a);
}

.scan-sub {
  margin: 4px 0 0;
  font-size: 11.5px;
  color: var(--ec-text-faint, #94a3b8);
}

.scan-file {
  display: none;
}

.scan-drop {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 22px 16px;
  text-align: center;
  border-radius: 14px;
  border: 2px dashed var(--ec-border, #e5e7eb);
  background: var(--ec-surface-muted, #f8fafc);
  cursor: pointer;
  transition: border-color 0.2s ease, background 0.2s ease, transform 0.2s ease;
}

.scan-drop:hover,
.scan-drop:focus-visible {
  border-color: var(--ec-cobalt-bright, #3b82f6);
  outline: none;
}

.scan-drop.is-drag {
  border-color: var(--ec-lime-strong, #16a34a);
  background: color-mix(in srgb, var(--ec-lime, #22c55e) 10%, transparent);
  transform: translateY(-1px);
}

.scan-drop.is-busy {
  pointer-events: none;
  opacity: 0.7;
}

.scan-drop-icon {
  font-size: 22px;
  line-height: 1;
  color: var(--ec-cobalt-bright, #3b82f6);
}

.scan-drop-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--ec-text, #0f172a);
}

.scan-drop-hint {
  font-size: 11.5px;
  color: var(--ec-text-faint, #94a3b8);
}

.scan-drop-or {
  margin-top: 2px;
  font-size: 11px;
  color: var(--ec-text-dim, #475569);
  text-decoration: underline;
}

.scan-samples {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 14px;
}

.scan-samples .mono-label {
  font-size: 10.5px;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  color: var(--ec-text-faint, #94a3b8);
}

.scan-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.scan-chip {
  padding: 6px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  color: var(--ec-text, #0f172a);
  background: var(--ec-surface-muted, #f1f5f9);
  border: 1px solid var(--ec-border, #e5e7eb);
  cursor: pointer;
  transition: border-color 0.18s ease, color 0.18s ease, background 0.18s ease;
}

.scan-chip:hover:not(:disabled) {
  border-color: var(--ec-cobalt-bright, #3b82f6);
  color: var(--ec-cobalt-bright, #3b82f6);
}

.scan-chip:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

/* ---------- scanning steps ---------- */
.scan-steps {
  list-style: none;
  margin: 16px 0 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.scan-step {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12.5px;
  color: var(--ec-text-faint, #94a3b8);
  transition: color 0.2s ease;
}

.scan-step-dot {
  width: 9px;
  height: 9px;
  flex: 0 0 auto;
  border-radius: 999px;
  background: var(--ec-border, #e5e7eb);
}

.scan-step.is-active {
  color: var(--ec-text, #0f172a);
  font-weight: 600;
}

.scan-step.is-active .scan-step-dot {
  background: var(--ec-cobalt-bright, #3b82f6);
  animation: scan-pulse 1s ease-in-out infinite;
}

.scan-step.is-done {
  color: var(--ec-text-dim, #475569);
}

.scan-step.is-done .scan-step-dot {
  background: var(--ec-ok, #16a34a);
}

@keyframes scan-pulse {
  0%,
  100% {
    box-shadow: 0 0 0 0 rgba(59, 130, 246, 0.45);
  }
  50% {
    box-shadow: 0 0 0 5px rgba(59, 130, 246, 0);
  }
}

/* ---------- live OCR progress ---------- */
.scan-progress {
  margin-top: 14px;
}

.scan-progress-track {
  height: 6px;
  border-radius: 999px;
  background: var(--ec-surface-muted, #f1f5f9);
  border: 1px solid var(--ec-border, #e5e7eb);
  overflow: hidden;
}

.scan-progress-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(
    90deg,
    var(--ec-cobalt-bright, #3b82f6),
    var(--ec-lime-strong, #16a34a)
  );
  transition: width 0.25s ease;
}

.scan-progress-label {
  display: block;
  margin-top: 7px;
  font-size: 11px;
  color: var(--ec-text-faint, #94a3b8);
}

/* ---------- result ---------- */
.scan-result {
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid var(--ec-border-soft, #eef2f7);
}

.scan-result-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.scan-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.scan-badge {
  padding: 3px 9px;
  border-radius: 999px;
  font-family: var(--ec-mono, ui-monospace, monospace);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  border: 1px solid transparent;
}

.scan-badge.is-preset {
  color: #1d4ed8;
  background: rgba(59, 130, 246, 0.12);
  border-color: rgba(59, 130, 246, 0.3);
}

.scan-badge.is-ocr {
  color: #6d28d9;
  background: rgba(139, 92, 246, 0.12);
  border-color: rgba(139, 92, 246, 0.3);
}

.scan-badge.is-conf.is-high {
  color: #047857;
  background: rgba(16, 185, 129, 0.12);
  border-color: rgba(16, 185, 129, 0.3);
}

.scan-badge.is-conf.is-medium {
  color: #b45309;
  background: rgba(245, 158, 11, 0.14);
  border-color: rgba(245, 158, 11, 0.32);
}

.scan-badge.is-conf.is-low {
  color: #b91c1c;
  background: rgba(239, 68, 68, 0.12);
  border-color: rgba(239, 68, 68, 0.3);
}

.scan-reset {
  border: none;
  background: none;
  padding: 0;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--ec-cobalt-bright, #3b82f6);
  cursor: pointer;
}

.scan-reset:hover {
  text-decoration: underline;
}

.scan-note {
  margin: 10px 0 0;
  padding: 9px 12px;
  border-radius: 10px;
  font-size: 11.5px;
  line-height: 1.5;
  color: var(--ec-text-dim, #475569);
  background: var(--ec-surface-muted, #f8fafc);
  border: 1px solid var(--ec-border, #e5e7eb);
}

.scan-note.is-warn {
  color: #b45309;
  background: rgba(245, 158, 11, 0.1);
  border-color: rgba(245, 158, 11, 0.32);
}

.scan-fields {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-top: 12px;
}

.scan-field {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--ec-surface-muted, #f8fafc);
  border: 1px solid var(--ec-border, #e5e7eb);
}

.scan-field .mono-label {
  font-size: 10px;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  color: var(--ec-text-faint, #94a3b8);
}

.scan-field b {
  font-size: 13px;
  font-weight: 600;
  color: var(--ec-text, #0f172a);
  overflow-wrap: anywhere;
}

.scan-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 14px;
}

.scan-impact {
  margin-top: 14px;
}

.scan-impact-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 8px;
}

.scan-impact-head .mono-label {
  font-size: 10.5px;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  color: var(--ec-text-faint, #94a3b8);
}

.scan-impact-hint {
  font-size: 11px;
  color: var(--ec-text-faint, #94a3b8);
}

/* ---------- transitions ---------- */
.fade-slide-enter-active {
  transition: opacity 0.26s var(--ec-ease-out, ease), transform 0.26s var(--ec-ease-spring, ease);
}

.fade-slide-leave-active {
  transition: opacity 0.16s ease, transform 0.16s ease;
}

.fade-slide-enter-from {
  opacity: 0;
  transform: translateY(-8px) scale(0.99);
}

.fade-slide-leave-to {
  opacity: 0;
  transform: translateY(-5px);
}

@media (max-width: 560px) {
  .scan-fields {
    grid-template-columns: 1fr;
  }
}
</style>
