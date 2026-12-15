<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('claim.newTitle') }}</h1>
        <p class="page-sub">{{ t('claim.newSubtitle') }}</p>
      </div>
    </div>

    <el-alert
      v-if="!employee"
      type="warning"
      :title="t('claim.noEmployee')"
      :closable="false"
      show-icon
      class="mb"
    />

    <div class="new-layout">
      <!-- ---------- form column ---------- -->
      <div class="new-col">
        <ReceiptScanner v-reveal @apply="applyScannedReceipt" />
        <div class="tile no-lift">
          <h2 class="tile-title">{{ t('claim.submission') }}</h2>

          <!-- Quick Fill (AI helper, retained) -->
          <div class="quick-parse">
            <div class="qp-head">
              <div class="qp-head-text">
                <strong>{{ t('claim.quickFill') }}</strong>
                <span class="qp-sub">{{ t('claim.quickFillSub') }}</span>
              </div>
            </div>

            <el-input
              v-model="parseText"
              type="textarea"
              :rows="2"
              maxlength="500"
              show-word-limit
              :placeholder="t('claim.quickFillPlaceholder')"
            />

            <div class="qp-actions">
              <el-button class="ai-btn" :loading="parseLoading" @click="runQuickParse">
                {{ t('claim.quickFill') }}
              </el-button>
              <span class="qp-hint">{{ t('claim.quickFillFallback') }}</span>
            </div>

            <transition name="fade-slide">
              <div v-if="parsed" class="qp-result">
                <div class="qp-result-head">
                  <span class="ai-source">
                    {{ parsed.source === 'ai' ? t('claim.sourceAi') : t('claim.sourceLocal') }}
                  </span>
                  <el-button link size="small" @click="dismissParsed">{{ t('claim.dismiss') }}</el-button>
                </div>

                <div class="qp-fields">
                  <span class="qp-chip">
                    <b>{{ t('claim.category') }}</b>{{ categoryLabel(parsed.category) }}
                  </span>
                  <span class="qp-chip">
                    <b>{{ t('claim.amount') }}</b>
                    <span class="tnum">
                      {{ parsed.amount > 0 ? formatMoney(parsed.amount) : t('claim.notDetected') }}
                    </span>
                  </span>
                </div>

                <div class="qp-desc">{{ parsed.description || '—' }}</div>

                <div class="qp-result-actions">
                  <el-button type="primary" size="small" round @click="applyParsed">
                    {{ t('claim.applyToForm') }}
                  </el-button>
                </div>
              </div>
            </transition>
          </div>

          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
            <el-form-item
              :label="t('claim.category')"
              prop="category"
              :class="{ 'field-flash': flash.category }"
            >
              <el-select
                v-model="form.category"
                :placeholder="t('claim.selectCategory')"
                style="width: 100%"
              >
                <el-option
                  v-for="opt in categoryOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>

            <el-form-item
              :label="t('claim.amountLabel')"
              prop="amount"
              :class="{ 'field-flash': flash.amount }"
            >
              <el-input-number
                v-model="form.amount"
                :min="0.01"
                :precision="2"
                :step="100"
                style="width: 100%"
              />
              <div class="limit-hint">
                {{ t('claim.singleLimit') }}:
                <b class="tnum">{{ formatMoney(limit) }}</b>
                <span class="hint-sep">·</span>
                {{ t('claim.remainingBudget') }}:
                <b class="tnum">{{ formatMoney(remaining) }}</b>
              </div>
            </el-form-item>

            <div class="field-row">
              <el-form-item
                :label="t('claim.expenseDate')"
                prop="expenseDate"
                :class="{ 'field-flash': flash.date }"
              >
                <el-date-picker
                  v-model="form.expenseDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  :placeholder="t('claim.expenseDate')"
                  style="width: 100%"
                />
              </el-form-item>

              <el-form-item
                :label="t('claim.merchant')"
                prop="merchant"
                :class="{ 'field-flash': flash.merchant }"
              >
                <el-input
                  v-model="form.merchant"
                  maxlength="80"
                  :placeholder="t('claim.merchantPlaceholder')"
                />
              </el-form-item>
            </div>

            <el-form-item
              :label="t('claim.descriptionLabel')"
              prop="description"
              :class="{ 'field-flash': flash.description }"
            >
              <el-input
                v-model="form.description"
                type="textarea"
                :rows="3"
                maxlength="255"
                show-word-limit
                :placeholder="t('claim.descriptionPlaceholder')"
              />
            </el-form-item>

            <!-- Attachments -->
            <el-form-item :label="t('claim.attachments') || 'Attach Receipt / Pictures (Optional)'">
              <div class="upload-area" @dragover.prevent @drop.prevent="handleDrop">
                <input
                  type="file"
                  id="file-input"
                  multiple
                  accept="image/jpeg,image/png,image/webp"
                  class="hidden-input"
                  @change="handleFileChange"
                />
                <label for="file-input" class="upload-label">
                  <span class="upload-icon">+</span>
                  <span class="upload-text">{{ t('claim.uploadHint') || 'Click or drag images to upload' }}</span>
                </label>
              </div>
              <div v-if="uploadingFiles.length > 0" class="upload-previews">
                <div v-for="(file, idx) in uploadingFiles" :key="idx" class="preview-card">
                  <img :src="file.preview" class="preview-img" />
                  <div v-if="file.status === 'uploading'" class="preview-overlay">
                    <el-progress type="circle" :percentage="file.progress" :width="40" />
                  </div>
                  <div v-if="file.status === 'error'" class="preview-overlay error">
                    <span class="error-icon">!</span>
                  </div>
                  <button type="button" class="remove-btn" @click="removeFile(idx)">×</button>
                </div>
              </div>
            </el-form-item>

            <div class="form-actions">
              <el-button class="ai-btn" :loading="aiLoading" @click="runAiCheck">
                {{ t('claim.policyCheck') }}
              </el-button>
              <el-button
                type="primary"
                size="large"
                :loading="submitting"
                class="submit-btn"
                @click="onSubmit"
              >
                {{ t('claim.submitClaim') }}
              </el-button>
            </div>
          </el-form>

          <!-- Policy check (AI helper, retained) -->
          <transition name="fade-slide">
            <div v-if="suggestion" class="ai-card">
              <div class="ai-head">
                <div class="ai-head-text">
                  <strong>{{ t('claim.policyCheck') }}</strong>
                  <span class="ai-source">
                    {{ suggestion.source === 'ai' ? t('dash.aiEndpoint') : t('dash.localRules') }}
                  </span>
                </div>
                <el-button link size="small" @click="dismissSuggestion">
                  {{ t('claim.dismiss') }}
                </el-button>
              </div>

              <div class="ai-row">
                <span class="ai-row-key">{{ t('claim.suggestedCategory') }}</span>
                <div class="ai-row-val">
                  <el-tag type="primary" round size="small">
                    {{ categoryLabel(suggestion.suggestedCategory) }}
                  </el-tag>
                  <el-button
                    v-if="suggestion.suggestedCategory !== form.category"
                    link
                    type="primary"
                    size="small"
                    @click="applySuggestedCategory"
                  >
                    {{ t('claim.apply') }}
                  </el-button>
                  <span v-else class="ai-ok">{{ t('claim.matchesCurrent') }}</span>
                </div>
              </div>

              <div class="ai-row">
                <span class="ai-row-key">{{ t('claim.policyRisk') }}</span>
                <div class="ai-row-val">
                  <span class="risk-pill" :class="`risk-${suggestion.riskLevel}`">
                    {{ String(suggestion.riskLevel).toUpperCase() }}
                  </span>
                  <span class="risk-note">{{ suggestion.riskNote }}</span>
                </div>
              </div>

              <div class="ai-row">
                <span class="ai-row-key">{{ t('claim.polishedDescription') }}</span>
                <div class="ai-desc">
                  <span>{{ suggestion.suggestedDescription }}</span>
                  <el-button
                    type="primary"
                    size="small"
                    round
                    @click="applySuggestedDescription"
                  >
                    {{ t('claim.apply') }}
                  </el-button>
                </div>
              </div>

              <p v-if="suggestion.notice" class="ai-notice">{{ suggestion.notice }}</p>
            </div>
          </transition>
        </div>
      </div>

      <!-- ---------- preview column ---------- -->
      <div class="new-col">
        <div v-reveal class="tile preview-tile">
          <span class="card-arrow corner" aria-hidden="true">↗</span>
          <h2 class="tile-title">{{ t('claim.preview') }}</h2>

          <div class="preview-grid">
            <div class="preview-item">
              <span class="preview-key">{{ t('claim.category') }}</span>
              <span class="preview-val">{{ categoryLabel(form.category) }}</span>
            </div>
            <div class="preview-item">
              <span class="preview-key">{{ t('claim.amount') }}</span>
              <span class="preview-val tnum">{{ formatMoney(lineAmount) }}</span>
            </div>
            <div class="preview-item">
              <span class="preview-key">{{ t('claim.expenseDate') }}</span>
              <span class="preview-val tnum">{{ form.expenseDate || '—' }}</span>
            </div>
            <div class="preview-item">
              <span class="preview-key">{{ t('claim.merchant') }}</span>
              <span class="preview-val">{{ form.merchant || '—' }}</span>
            </div>
            <div class="preview-item span-2">
              <span class="preview-key">{{ t('claim.currency') }}</span>
              <span class="preview-val preview-desc">
                {{
                  (form.currency || 'CNY') === 'CNY'
                    ? 'CNY'
                    : t('claim.currencyNormalized', { currency: form.currency })
                }}
              </span>
            </div>
            <div class="preview-item span-2">
              <span class="preview-key">{{ t('claim.descriptionLabel') }}</span>
              <span class="preview-val preview-desc">
                {{ composedDescription || t('claim.previewEmpty') }}
              </span>
            </div>
          </div>

          <p class="preview-hint">{{ t('claim.descriptionPreviewHint') }}</p>

          <div class="limit-banner" :class="`is-${limitState}`">
            <span class="limit-dot" aria-hidden="true"></span>
            <span class="limit-text">
              {{
                limitState === 'over'
                  ? t('claim.previewExceeds', { limit: formatMoney(limit) })
                  : limitState === 'near'
                    ? t('claim.previewNear', { limit: formatMoney(limit) })
                    : t('claim.previewWithin')
              }}
            </span>
            <b class="limit-ratio tnum">{{ formatMoney(lineAmount) }} / {{ formatMoney(limit) }}</b>
          </div>

          <div v-if="budgetMeta.loaded" class="limit-banner" :class="budgetExceeded ? 'is-over' : 'is-ok'">
            <span class="limit-dot" aria-hidden="true"></span>
            <span class="limit-text">
              {{
                budgetExceeded
                  ? t('claim.budgetExceeds', { remaining: formatMoney(remaining) })
                  : t('claim.budgetOk')
              }}
            </span>
            <b class="limit-ratio tnum">{{ formatMoney(remaining) }}</b>
          </div>
        </div>

        <!-- Latest result -->
        <transition name="fade-slide">
          <div v-if="latestClaim" class="tile">
            <h2 class="tile-title">
              <span>{{ t('claim.latestResult') }}</span>
              <el-tag :type="statusType(latestClaim.status)" round size="small">
                {{ statusLabel(latestClaim.status) }}
              </el-tag>
            </h2>

            <div class="result-grid">
              <div class="result-item span-2">
                <span class="result-key">{{ t('claim.claimNo') }}</span>
                <span class="result-val tnum">{{ latestClaim.claimNo }}</span>
              </div>
              <div class="result-item">
                <span class="result-key">{{ t('claim.claimId') }}</span>
                <span class="result-val tnum">#{{ latestClaim.id }}</span>
              </div>
              <div class="result-item">
                <span class="result-key">{{ t('claim.amount') }}</span>
                <span class="result-val tnum">{{ formatMoney(latestClaim.amount) }}</span>
              </div>
              <div class="result-item">
                <span class="result-key">{{ t('claim.budgetLeft') }}</span>
                <span class="result-val tnum">{{ formatMoney(latestClaim.remainingBudget) }}</span>
              </div>
              <div class="result-item">
                <span class="result-key">{{ t('claim.submittedAt') }}</span>
                <span class="result-val tnum">{{ formatDateTime(latestClaim.createdAt) }}</span>
              </div>
            </div>

            <el-button class="go-list" link type="primary" @click="goClaims">
              {{ t('claim.goToList') }} →
            </el-button>
          </div>
        </transition>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { submitClaim, uploadFile } from '../api/claim'
import { aiCheck, quickParse } from '../utils/aiAdvisor'
import ReceiptScanner from '../components/ReceiptScanner.vue'
import {
  broadcastDataChange,
  budgetMeta,
  budgetState,
  loadBudget as storeLoadBudget,
  loadClaims as storeLoadClaims
} from '../utils/cloudStore'
import { getEmployee } from '../utils/session'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'

const router = useRouter()
const employee = getEmployee()
const limit = Number(employee?.singleLimit) || 0

const CATEGORY_KEYS = {
  TRAVEL: 'dash.catTravel',
  HOTEL: 'dash.catHotel',
  CLIENT_MEAL: 'dash.catMeal',
  EQUIPMENT: 'dash.catEquipment'
}
const CATEGORY_ORDER = ['TRAVEL', 'HOTEL', 'CLIENT_MEAL', 'EQUIPMENT']

// Reactive so labels follow the language switcher.
const categoryOptions = computed(() =>
  CATEGORY_ORDER.map((value) => ({ value, label: t(CATEGORY_KEYS[value]) }))
)

function categoryLabel(code) {
  return CATEGORY_KEYS[code] ? t(CATEGORY_KEYS[code]) : code
}

const formRef = ref()
const submitting = ref(false)
const latestClaim = ref(null)
// Shared reactive budget (also feeds the AI context / quick-parse helpers).
const budget = budgetState

const aiLoading = ref(false)
const suggestion = ref(null)

const parseText = ref('')
const parseLoading = ref(false)
const parsed = ref(null)

// Fields just populated by the receipt scanner — drives the flash highlight.
const flash = reactive({
  category: false,
  amount: false,
  merchant: false,
  date: false,
  description: false
})
let flashTimer = null

const uploadingFiles = ref([])

const form = reactive({
  category: 'TRAVEL',
  amount: 100,
  currency: 'CNY',
  expenseDate: '',
  merchant: '',
  description: ''
})

const rules = {
  category: [{ required: true, message: t('claim.categoryRule'), trigger: 'change' }],
  amount: [{ required: true, message: t('claim.amountRule'), trigger: 'blur' }],
  description: [{ required: true, message: t('claim.descriptionRule'), trigger: 'blur' }]
}

const lineAmount = computed(() => Number(form.amount) || 0)
const remaining = computed(() => Number(budget.remainingBudget) || 0)
const amountOverLimit = computed(() => limit > 0 && lineAmount.value > limit)
// Warn once the line is within 20% of the single-claim ceiling.
const amountNearLimit = computed(
  () => limit > 0 && !amountOverLimit.value && lineAmount.value >= limit * 0.8
)
const limitState = computed(() => {
  if (amountOverLimit.value) return 'over'
  if (amountNearLimit.value) return 'near'
  return 'ok'
})
// Department budget guard: only meaningful once the budget has been loaded.
const budgetExceeded = computed(() => budgetMeta.loaded && lineAmount.value > remaining.value)

// Merchant + date are folded into the description the service persists.
const composedDescription = computed(() => {
  const parts = []
  if (form.merchant && form.merchant.trim()) parts.push(form.merchant.trim())
  if (form.expenseDate) parts.push(`(${form.expenseDate})`)
  if (form.description && form.description.trim()) parts.push(form.description.trim())
  return parts.join(' ')
})

function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

function formatDateTime(value) {
  if (!value) return '—'
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return String(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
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
    case 'CANCELLED':
      return 'info'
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
      return status
  }
}

async function loadBudget({ evict = false } = {}) {
  if (!employee?.departmentId) return
  try {
    await storeLoadBudget({ evict })
  } catch {
    /* keep the last known budget for the AI context */
  }
}

async function runAiCheck() {
  if (!employee) return
  const description = (form.description || '').trim()
  if (!description) {
    ElMessage.warning(t('claim.needDescription'))
    return
  }
  aiLoading.value = true
  try {
    suggestion.value = await aiCheck(
      { category: form.category, amount: lineAmount.value, description },
      {
        singleLimit: employee.singleLimit,
        remainingBudget: budget.remainingBudget,
        departmentName: employee.departmentName
      }
    )
  } catch (error) {
    ElMessage.error(error.message || t('claim.aiError'))
  } finally {
    aiLoading.value = false
  }
}

function applySuggestedCategory() {
  if (!suggestion.value) return
  form.category = suggestion.value.suggestedCategory
  ElMessage.success(t('claim.appliedCategory'))
}

function applySuggestedDescription() {
  if (!suggestion.value) return
  form.description = suggestion.value.suggestedDescription
  ElMessage.success(t('claim.appliedDescription'))
}

function dismissSuggestion() {
  suggestion.value = null
}

async function runQuickParse() {
  const note = (parseText.value || '').trim()
  if (!note) {
    ElMessage.warning(t('claim.needNote'))
    return
  }
  parseLoading.value = true
  try {
    parsed.value = await quickParse(note, {
      defaultCategory: form.category,
      singleLimit: employee?.singleLimit,
      remainingBudget: budget.remainingBudget,
      departmentName: employee?.departmentName
    })
  } catch (error) {
    ElMessage.error(error.message || t('claim.parseError'))
  } finally {
    parseLoading.value = false
  }
}

function applyParsed() {
  if (!parsed.value) return
  if (parsed.value.category) form.category = parsed.value.category
  if (parsed.value.amount > 0) form.amount = parsed.value.amount
  if (parsed.value.description) form.description = parsed.value.description
  ElMessage.success(t('claim.appliedParsed'))
}

function dismissParsed() {
  parsed.value = null
}

/**
 * Apply the fields extracted by the Receipt Scanner to the form, highlighting
 * each filled input so the change is visible. Every value stays editable.
 */
function applyScannedReceipt(payload) {
  if (!payload) return
  if (payload.category) {
    form.category = payload.category
    flash.category = true
  }
  if (payload.amount > 0) {
    form.amount = payload.amount
    flash.amount = true
  }
  if (payload.currency) {
    form.currency = payload.currency
  }
  if (payload.merchant) {
    form.merchant = payload.merchant
    flash.merchant = true
  }
  if (payload.date) {
    form.expenseDate = payload.date
    flash.date = true
  }
  if (payload.description) {
    form.description = payload.description
    flash.description = true
  }
  ElMessage.success(t('scan.autofilled'))
  if (flashTimer) clearTimeout(flashTimer)
  flashTimer = setTimeout(() => {
    Object.keys(flash).forEach((key) => {
      flash[key] = false
    })
  }, 1600)
}

function handleFileChange(e) {
  const files = Array.from(e.target.files)
  addFiles(files)
}

function handleDrop(e) {
  const files = Array.from(e.dataTransfer.files)
  addFiles(files)
}

function addFiles(files) {
  files.forEach(file => {
    if (!file.type.match(/image\/(jpeg|png|webp)/)) {
      ElMessage.error(`${file.name}: ${t('claim.unsupportedType') || 'Unsupported file type'}`)
      return
    }
    if (file.size > 10 * 1024 * 1024) {
      ElMessage.error(`${file.name}: ${t('claim.tooLarge') || 'File too large (max 10MB)'}`)
      return
    }

    const item = reactive({
      file,
      preview: URL.createObjectURL(file),
      progress: 0,
      status: 'uploading',
      url: ''
    })
    uploadingFiles.value.push(item)
    doUpload(item)
  })
}

async function doUpload(item) {
  try {
    const url = await uploadFile(item.file)
    item.url = url
    item.status = 'success'
    item.progress = 100
  } catch (err) {
    item.status = 'error'
    ElMessage.error(err.message || 'Upload failed')
  }
}

function removeFile(idx) {
  const item = uploadingFiles.value[idx]
  if (item.preview) URL.revokeObjectURL(item.preview)
  uploadingFiles.value.splice(idx, 1)
}

function goClaims() {
  router.push('/claims')
}

function onSubmit() {
  if (!employee?.id) return
  if (lineAmount.value <= 0) {
    ElMessage.warning(t('claim.amountRule'))
    return
  }
  if (amountOverLimit.value) {
    ElMessage.warning(t('claim.amountExceeds', { limit: formatMoney(limit) }))
    return
  }
  if (budgetExceeded.value) {
    ElMessage.warning(t('claim.budgetExceeds', { remaining: formatMoney(remaining.value) }))
    return
  }

  formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      const attachments = uploadingFiles.value
        .filter(f => f.status === 'success')
        .map(f => f.url)
        .join(',')

      const vo = await submitClaim({
        employeeId: employee.id,
        category: form.category,
        amount: lineAmount.value,
        description: composedDescription.value,
        attachments
      })
      latestClaim.value = vo
      ElMessage.success(t('claim.submittedOk', { no: vo.claimNo, status: statusLabel(vo.status) }))
      form.amount = 100
      form.expenseDate = ''
      form.merchant = ''
      form.description = ''
      uploadingFiles.value.forEach(f => {
        if (f.preview) URL.revokeObjectURL(f.preview)
      })
      uploadingFiles.value = []
      suggestion.value = null
      // The deduct evicted the cached budget — refresh it (→ MISS), pull the
      // updated ledger and tell the Dashboard / My Claims / Team Budget tabs to
      // pick up the new balances without a manual reload.
      await Promise.all([loadBudget({ evict: true }), loadClaims()])
      broadcastDataChange()
    } catch (error) {
      ElMessage.error(error.message || t('claim.submitError'))
    } finally {
      submitting.value = false
    }
  })
}

async function loadClaims() {
  if (!employee?.id) return
  try {
    await storeLoadClaims()
  } catch {
    /* keep the previous ledger on failure */
  }
}

loadBudget()
</script>

<style scoped>
.mb {
  margin-bottom: 16px;
}

.new-layout {
  display: grid;
  grid-template-columns: minmax(0, 7fr) minmax(0, 5fr);
  gap: 16px;
  align-items: start;
}

.new-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.form-actions {
  display: flex;
  gap: 10px;
}

.ai-btn {
  --el-button-bg-color: var(--ec-lime);
  --el-button-border-color: var(--ec-lime-strong);
  --el-button-text-color: #ffffff;
  --el-button-hover-bg-color: var(--ec-lime-strong);
  --el-button-hover-border-color: var(--ec-ink);
  --el-button-hover-text-color: #ffffff;
  --el-button-active-bg-color: var(--ec-lime-strong);
  --el-button-active-border-color: var(--ec-ink);
  --el-button-active-text-color: #ffffff;
  flex: 0 0 auto;
  font-weight: 600;
}

.submit-btn {
  flex: 1;
  font-weight: 600;
}

.limit-hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--ec-text-faint);
}

.limit-hint b {
  color: var(--ec-text);
}

.hint-sep {
  margin: 0 6px;
  color: var(--ec-text-faint);
}

/* ---------- quick fill ---------- */
.quick-parse {
  margin-bottom: 18px;
  padding: 14px 16px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.qp-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.qp-head-text {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.qp-head-text strong {
  font-size: 13.5px;
}

.qp-sub {
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

.qp-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
}

.qp-hint {
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

.qp-result {
  margin-top: 12px;
  padding: 12px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface);
  border: 1px solid var(--ec-border);
}

.qp-result-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.qp-fields {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 8px 0;
}

.qp-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: var(--ec-radius-sm);
  font-size: 12px;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.qp-chip b {
  font-size: 10.5px;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--ec-text-faint);
}

.qp-desc {
  font-size: 12.5px;
  line-height: 1.55;
  color: var(--ec-text);
}

.qp-result-actions {
  margin-top: 10px;
}

/* ---------- policy check ---------- */
.ai-card {
  margin-top: 16px;
  padding: 14px 16px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.ai-head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ai-head-text {
  display: flex;
  flex-direction: column;
  flex: 1;
  line-height: 1.3;
}

.ai-head-text strong {
  font-size: 13.5px;
}

.ai-source {
  font-size: 11px;
  color: var(--ec-text-faint);
}

.ai-row {
  display: grid;
  grid-template-columns: 122px minmax(0, 1fr);
  gap: 10px;
  align-items: start;
  padding: 9px 0;
  border-top: 1px solid var(--ec-border-soft);
}

.ai-row:first-of-type {
  margin-top: 6px;
}

.ai-row-key {
  font-size: 12px;
  color: var(--ec-text-dim);
  padding-top: 2px;
}

.ai-row-val {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.ai-ok {
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

.risk-pill {
  padding: 2px 9px;
  border-radius: 999px;
  font-family: var(--ec-mono);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.risk-low {
  color: #15803d;
  background: rgba(52, 211, 153, 0.14);
  border: 1px solid rgba(52, 211, 153, 0.4);
}

.risk-medium {
  color: #b45309;
  background: rgba(251, 191, 36, 0.14);
  border: 1px solid rgba(251, 191, 36, 0.4);
}

.risk-high {
  color: #b91c1c;
  background: rgba(248, 113, 113, 0.14);
  border: 1px solid rgba(248, 113, 113, 0.4);
}

.risk-note {
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--ec-text);
}

.ai-desc {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  font-size: 12.5px;
  line-height: 1.55;
  color: var(--ec-text);
  background: var(--ec-surface);
  border: 1px solid var(--ec-border);
}

.ai-desc .el-button {
  flex: 0 0 auto;
}

.ai-notice {
  margin: 8px 0 0;
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

/* ---------- preview ---------- */
.preview-tile {
  position: relative;
}

.preview-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.preview-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
  min-width: 0;
}

.preview-item.span-2 {
  grid-column: span 2;
}

.preview-key {
  font-size: 11px;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--ec-text-faint);
}

.preview-val {
  font-size: 14px;
  font-weight: 600;
  color: var(--ec-text);
  overflow-wrap: anywhere;
}

.preview-desc {
  font-weight: 500;
  line-height: 1.5;
  color: var(--ec-text-dim);
}

.preview-hint {
  margin: 12px 0 0;
  font-size: 11.5px;
  color: var(--ec-text-faint);
}

.limit-banner {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-top: 12px;
  padding: 11px 14px;
  border-radius: var(--ec-radius-sm);
  font-size: 13px;
  font-weight: 600;
  transition: color 0.25s ease, background 0.25s ease, border-color 0.25s ease;
}

.limit-text {
  flex: 1 1 auto;
  min-width: 0;
}

.limit-ratio {
  flex: 0 0 auto;
  font-family: var(--ec-mono);
  font-size: 12px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  font-feature-settings: 'tnum' 1;
  white-space: nowrap;
  opacity: 0.85;
}

.limit-dot {
  width: 8px;
  height: 8px;
  flex: 0 0 auto;
  border-radius: 999px;
}

.limit-banner.is-ok {
  color: #15803d;
  background: rgba(22, 163, 74, 0.09);
  border: 1px solid rgba(22, 163, 74, 0.28);
}

.limit-banner.is-ok .limit-dot {
  background: var(--ec-ok);
}

.limit-banner.is-near {
  color: #b45309;
  background: rgba(217, 119, 6, 0.1);
  border: 1px solid rgba(217, 119, 6, 0.32);
}

.limit-banner.is-near .limit-dot {
  background: var(--ec-warn);
  animation: limit-pulse 1.1s ease-in-out infinite;
}

@keyframes limit-pulse {
  0%,
  100% {
    box-shadow: 0 0 0 0 rgba(217, 119, 6, 0.45);
  }
  50% {
    box-shadow: 0 0 0 5px rgba(217, 119, 6, 0);
  }
}

.limit-banner.is-over {
  color: #b91c1c;
  background: rgba(220, 38, 38, 0.09);
  border: 1px solid rgba(220, 38, 38, 0.3);
}

.limit-banner.is-over .limit-dot {
  background: var(--ec-danger);
}

/* ---------- latest result ---------- */
.result-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.result-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.result-item.span-2 {
  grid-column: span 2;
}

.result-key {
  font-size: 11px;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--ec-text-faint);
}

.result-val {
  font-size: 15px;
  font-weight: 700;
}

.go-list {
  margin-top: 12px;
  font-weight: 600;
}

/* ---------- transitions ---------- */
.fade-slide-enter-active {
  transition: opacity 0.26s var(--ec-ease-out), transform 0.26s var(--ec-ease-spring);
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

@media (max-width: 992px) {
  .new-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 560px) {
  .field-row {
    grid-template-columns: 1fr;
    gap: 0;
  }
}

/* ---------- upload ---------- */
.upload-area {
  border: 2px dashed var(--ec-border);
  border-radius: var(--ec-radius-sm);
  padding: 20px;
  text-align: center;
  transition: border-color 0.2s;
  cursor: pointer;
}

.upload-area:hover {
  border-color: var(--ec-cobalt-bright);
}

.hidden-input {
  display: none;
}

.upload-label {
  display: flex;
  flex-direction: column;
  align-items: center;
  cursor: pointer;
}

.upload-icon {
  font-size: 24px;
  color: var(--ec-text-faint);
  margin-bottom: 8px;
}

.upload-text {
  font-size: 13px;
  color: var(--ec-text-dim);
}

.upload-previews {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 12px;
}

.preview-card {
  position: relative;
  width: 80px;
  height: 80px;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid var(--ec-border);
  background: var(--ec-surface-muted);
}

.preview-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.preview-overlay {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background: rgba(255, 255, 255, 0.7);
  display: flex;
  align-items: center;
  justify-content: center;
}

.preview-overlay.error {
  background: rgba(248, 113, 113, 0.2);
}

.error-icon {
  color: var(--ec-danger);
  font-weight: bold;
  font-size: 20px;
}

.remove-btn {
  position: absolute;
  top: 4px;
  right: 4px;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.5);
  color: white;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  cursor: pointer;
  z-index: 2;
}

.remove-btn:hover {
  background: rgba(0, 0, 0, 0.7);
}

/* ---------- receipt-scanner autofill highlight ---------- */
.field-flash {
  border-radius: var(--ec-radius-sm);
  animation: field-flash 1.6s ease;
}

@keyframes field-flash {
  0% {
    box-shadow: 0 0 0 0 rgba(34, 197, 94, 0.45);
    background: rgba(34, 197, 94, 0.12);
  }
  100% {
    box-shadow: 0 0 0 8px rgba(34, 197, 94, 0);
    background: transparent;
  }
}
</style>
