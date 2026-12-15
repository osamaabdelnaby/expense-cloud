<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ isManager ? t('claim.allClaims') : t('claim.myClaims') }}</h1>
        <p class="page-sub">{{ isManager ? t('claim.allSubtitle') : t('claim.subtitle') }}</p>
      </div>
      <el-button type="primary" round @click="goNewClaim">
        {{ t('nav.newClaim') }}
      </el-button>
    </div>

    <el-alert
      v-if="!employee"
      type="warning"
      :title="t('claim.noEmployee')"
      :closable="false"
      show-icon
      class="mb"
    />

    <div v-reveal class="tile no-lift table-tile">
      <h2 class="tile-title">
        <span>{{ isManager ? t('claim.allClaims') : t('claim.myClaims') }}</span>
        <span class="title-tail">
          <span class="found-count tnum">{{ t('claim.claimsFound', { count: filteredClaims.length }) }}</span>
          <el-button
            size="small"
            round
            :disabled="!filteredClaims.length"
            @click="exportCsv"
          >
            {{ t('claim.exportCsv') }}
          </el-button>
          <el-button size="small" round :loading="listLoading" @click="loadClaims">
            {{ t('claim.refresh') }}
          </el-button>
        </span>
      </h2>

      <!-- toolbar: search + category filter -->
      <div class="toolbar">
        <el-input
          v-model="search"
          class="tool-search"
          clearable
          :placeholder="t('claim.searchPlaceholder')"
        />
        <el-select
          v-model="categoryFilter"
          class="tool-cat"
          :placeholder="t('claim.filterCategory')"
        >
          <el-option :label="t('claim.allCategories')" value="ALL" />
          <el-option
            v-for="opt in categoryOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </div>

      <!-- status distribution meter -->
      <div v-if="claims.length" class="ledger-bar">
        <span
          v-for="seg in statusSegments"
          :key="seg.value"
          class="ledger-seg"
          :class="`seg-${seg.value}`"
          :style="{ width: seg.pct + '%' }"
          :title="`${seg.label}: ${seg.count}`"
        ></span>
      </div>

      <!-- status filter chips -->
      <div class="claim-filters">
        <button
          v-for="option in statusFilters"
          :key="option.value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': filter === option.value }"
          @click="filter = option.value"
        >
          {{ option.label }}
          <span class="filter-count tnum">{{ option.count }}</span>
        </button>
      </div>

      <el-table
        class="claims-table"
        :data="filteredClaims"
        v-loading="listLoading"
        :empty-text="hasFilters ? t('claim.noMatch') : t('claim.noClaims')"
        stripe
      >
        <el-table-column
          prop="claimNo"
          :label="t('claim.tableClaimNo')"
          min-width="150"
          class-name="col-nowrap"
        >
          <template #default="{ row }">
            <div class="no-cell">
              <span>{{ row.claimNo }}</span>
              <el-tooltip v-if="row.attachments" :content="t('claim.hasAttachments') || 'Has Attachments'">
                <el-badge :value="row.attachments.split(',').length" class="att-badge" type="info" />
              </el-tooltip>
            </div>
          </template>
        </el-table-column>
        <el-table-column
          v-if="isManager"
          :label="t('claim.tableEmployee')"
          min-width="160"
          class-name="col-nowrap"
        >
          <template #default="{ row }">
            <div class="emp-cell">
              <span class="emp-name">{{ row.employeeName || '—' }}</span>
              <span v-if="row.departmentName" class="emp-dept">{{ row.departmentName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column :label="t('claim.tableCategory')" min-width="120" class-name="col-nowrap">
          <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
        </el-table-column>
        <el-table-column :label="t('claim.tableAmount')" min-width="120" class-name="col-amount">
          <template #default="{ row }">
            <span class="amount-cell tnum">{{ formatMoney(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column :label="t('claim.tableStatus')" min-width="150" class-name="col-nowrap">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small" round class="status-tag">
              <span class="status-dot" aria-hidden="true"></span>
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column
          :label="t('claim.tableBudgetLeft')"
          min-width="130"
          class-name="col-amount"
        >
          <template #default="{ row }">
            <span class="amount-cell tnum">{{ formatMoney(row.remainingBudget) }}</span>
          </template>
        </el-table-column>
        <el-table-column
          prop="description"
          :label="t('claim.tableDescription')"
          min-width="180"
          show-overflow-tooltip
        />
        <el-table-column
          :label="t('claim.tableAction')"
          width="360"
          fixed="right"
          class-name="col-actions"
        >
          <template #default="{ row }">
            <el-button type="primary" size="small" link @click="openDetails(row)">
              {{ t('claim.viewDetails') }}
            </el-button>
            <el-button
              v-if="canEdit(row.status)"
              type="primary"
              size="small"
              link
              :disabled="approvingId === row.id || rejectingId === row.id || cancellingId === row.id"
              @click="openEdit(row)"
            >
              {{ t('claim.edit') }}
            </el-button>
            <el-button
              v-if="isManager && canReview(row.status)"
              type="success"
              size="small"
              link
              :loading="approvingId === row.id"
              :disabled="rejectingId === row.id || cancellingId === row.id"
              @click="onApprove(row)"
            >
              {{ t('claim.approve') }}
            </el-button>
            <el-button
              v-if="isManager && canReview(row.status)"
              type="warning"
              size="small"
              link
              :loading="rejectingId === row.id"
              :disabled="approvingId === row.id || cancellingId === row.id"
              @click="onReject(row)"
            >
              {{ t('claim.reject') }}
            </el-button>
            <el-button
              v-if="canCancel(row.status)"
              type="danger"
              size="small"
              link
              :loading="cancellingId === row.id"
              :disabled="approvingId === row.id || rejectingId === row.id"
              @click="onCancel(row)"
            >
              {{ t('claim.cancel') }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- details dialog -->
    <el-dialog
      v-model="detailsVisible"
      :title="t('claim.detailsTitle')"
      width="440px"
      align-center
    >
      <div v-if="activeClaim" class="detail-grid">
        <div class="detail-item span-2">
          <span class="detail-key">{{ t('claim.claimNo') }}</span>
          <span class="detail-val tnum">{{ activeClaim.claimNo }}</span>
        </div>
        <div v-if="isManager" class="detail-item">
          <span class="detail-key">{{ t('claim.tableEmployee') }}</span>
          <span class="detail-val">{{ activeClaim.employeeName || '—' }}</span>
        </div>
        <div v-if="isManager" class="detail-item">
          <span class="detail-key">{{ t('claim.tableDepartment') }}</span>
          <span class="detail-val">{{ activeClaim.departmentName || '—' }}</span>
        </div>
        <div class="detail-item">
          <span class="detail-key">{{ t('claim.tableCategory') }}</span>
          <span class="detail-val">{{ categoryLabel(activeClaim.category) }}</span>
        </div>
        <div class="detail-item">
          <span class="detail-key">{{ t('claim.amount') }}</span>
          <span class="detail-val tnum">{{ formatMoney(activeClaim.amount) }}</span>
        </div>
        <div class="detail-item">
          <span class="detail-key">{{ t('dash.thSubmitted') }}</span>
          <span class="detail-val tnum">{{ formatWhen(activeClaim.createdAt) }}</span>
        </div>
        <div class="detail-item">
          <span class="detail-key">{{ t('claim.tableBudgetLeft') }}</span>
          <span class="detail-val tnum">{{ formatMoney(activeClaim.remainingBudget) }}</span>
        </div>
        <div class="detail-item span-2">
          <span class="detail-key">{{ t('claim.tableStatus') }}</span>
          <span class="detail-val">
            <el-tag :type="statusType(activeClaim.status)" size="small" round class="status-tag">
              <span class="status-dot" aria-hidden="true"></span>
              {{ statusLabel(activeClaim.status) }}
            </el-tag>
          </span>
        </div>
        <div class="detail-item span-2">
          <span class="detail-key">{{ t('claim.tableDescription') }}</span>
          <span class="detail-val detail-desc">{{ activeClaim.description }}</span>
        </div>
        <div v-if="activeClaim.attachments" class="detail-item span-2">
          <span class="detail-key">{{ t('claim.attachments') || 'Attachments' }}</span>
          <div class="detail-attachments">
            <el-image
              v-for="(url, idx) in activeClaim.attachments.split(',')"
              :key="idx"
              :src="resolveAttachmentUrl(url)"
              :preview-src-list="activeClaim.attachments.split(',').map(resolveAttachmentUrl)"
              :initial-index="idx"
              fit="cover"
              class="att-thumb"
              preview-teleported
            />
          </div>
        </div>
      </div>

      <template #footer>
        <el-button @click="detailsVisible = false">{{ t('claim.close') }}</el-button>
        <el-button
          v-if="activeClaim && canEdit(activeClaim.status)"
          type="primary"
          plain
          @click="onEditFromDialog"
        >
          {{ t('claim.edit') }}
        </el-button>
        <el-button
          v-if="activeClaim && canCancel(activeClaim.status)"
          type="danger"
          @click="onCancelFromDialog"
        >
          {{ t('claim.cancel') }}
        </el-button>
        <el-button
          v-if="activeClaim && isManager && canReview(activeClaim.status)"
          type="warning"
          plain
          @click="onRejectFromDialog"
        >
          {{ t('claim.reject') }}
        </el-button>
        <el-button
          v-if="activeClaim && isManager && canReview(activeClaim.status)"
          type="success"
          plain
          @click="onApproveFromDialog"
        >
          {{ t('claim.approve') }}
        </el-button>
      </template>
    </el-dialog>

    <!-- edit dialog (PENDING claims only) -->
    <el-dialog
      v-model="editVisible"
      :title="t('claim.editTitle')"
      width="460px"
      align-center
    >
      <el-form
        ref="editFormRef"
        :model="editForm"
        :rules="editRules"
        label-position="top"
        @submit.prevent
      >
        <el-form-item :label="t('claim.category')" prop="category">
          <el-select v-model="editForm.category" style="width: 100%">
            <el-option
              v-for="opt in categoryOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item :label="t('claim.amountLabel')" prop="amount">
          <el-input-number
            v-model="editForm.amount"
            :min="0.01"
            :precision="2"
            :step="100"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item :label="t('claim.descriptionLabel')" prop="description">
          <el-input
            v-model="editForm.description"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
          />
        </el-form-item>

        <!-- Edit Attachments -->
        <el-form-item :label="t('claim.attachments') || 'Attachments'">
          <div class="upload-area" @dragover.prevent @drop.prevent="handleDrop">
            <input
              type="file"
              id="edit-file-input"
              multiple
              accept="image/jpeg,image/png,image/webp"
              class="hidden-input"
              @change="handleFileChange"
            />
            <label for="edit-file-input" class="upload-label">
              <span class="upload-icon">+</span>
              <span class="upload-text">{{ t('claim.uploadHint') || 'Click or drag images to upload' }}</span>
            </label>
          </div>
          <div v-if="editUploadingFiles.length > 0" class="upload-previews">
            <div v-for="(file, idx) in editUploadingFiles" :key="idx" class="preview-card">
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
      </el-form>

      <template #footer>
        <el-button @click="editVisible = false">{{ t('claim.close') }}</el-button>
        <el-button type="primary" :loading="editSaving" @click="saveEdit">
          {{ t('claim.saveEdit') }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { approveClaim, cancelClaim, rejectClaim, updateClaim, uploadFile, resolveAttachmentUrl } from '../api/claim'
import {
  broadcastDataChange,
  claimsState,
  loadClaims as storeLoadClaims,
  onExternalDataChange
} from '../utils/cloudStore'
import { getEmployee } from '../utils/session'
import { isManager } from '../utils/role'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'

const router = useRouter()
const employee = getEmployee()

const CATEGORY_KEYS = {
  TRAVEL: 'dash.catTravel',
  HOTEL: 'dash.catHotel',
  CLIENT_MEAL: 'dash.catMeal',
  EQUIPMENT: 'dash.catEquipment'
}
const CATEGORY_ORDER = ['TRAVEL', 'HOTEL', 'CLIENT_MEAL', 'EQUIPMENT']

const categoryOptions = computed(() =>
  CATEGORY_ORDER.map((value) => ({ value, label: t(CATEGORY_KEYS[value]) }))
)

function categoryLabel(code) {
  return CATEGORY_KEYS[code] ? t(CATEGORY_KEYS[code]) : code
}

// Shared reactive ledger: a claim submitted on the New Claim tab (or in a
// sibling browser tab) shows up here without a manual reload.
const claims = computed(() => claimsState.list)
const listLoading = ref(false)
const cancellingId = ref(null)
const approvingId = ref(null)
const rejectingId = ref(null)

const search = ref('')
const categoryFilter = ref('ALL')
const filter = ref('ALL')

const detailsVisible = ref(false)
const activeClaim = ref(null)

// ---- edit dialog (PENDING claims only) ------------------------------------
const editVisible = ref(false)
const editSaving = ref(false)
const editTarget = ref(null)
const editFormRef = ref(null)
const editUploadingFiles = ref([])
const editForm = reactive({ category: '', amount: 0, description: '' })
const editRules = {
  category: [{ required: true, message: t('claim.categoryRule'), trigger: 'change' }],
  amount: [{ required: true, message: t('claim.amountRule'), trigger: 'change' }],
  description: [{ required: true, message: t('claim.descriptionRule'), trigger: 'blur' }]
}

const hasFilters = computed(
  () => Boolean(search.value.trim()) || categoryFilter.value !== 'ALL' || filter.value !== 'ALL'
)

// A claim is pending while it awaits a decision. 'PENDING' is the current code;
// 'PENDING_REVIEW' is handled as a legacy alias so older rows still render.
function isPending(status) {
  return status === 'PENDING' || status === 'PENDING_REVIEW'
}

const statusFilters = computed(() => {
  const countBy = (status) => claims.value.filter((c) => c.status === status).length
  return [
    { label: t('claim.filterAll'), value: 'ALL', count: claims.value.length },
    { label: t('claim.filterApproved'), value: 'APPROVED', count: countBy('APPROVED') },
    {
      label: t('claim.filterPending'),
      value: 'PENDING',
      count: claims.value.filter((c) => isPending(c.status)).length
    },
    { label: t('claim.filterRejected'), value: 'REJECTED', count: countBy('REJECTED') },
    { label: t('claim.filterCancelled'), value: 'CANCELLED', count: countBy('CANCELLED') }
  ]
})

// Status filter + category filter + free-text search (claim no / description).
const filteredClaims = computed(() => {
  const needle = search.value.trim().toLowerCase()
  return claims.value.filter((claim) => {
    if (filter.value !== 'ALL') {
      if (filter.value === 'PENDING') {
        if (!isPending(claim.status)) return false
      } else if (claim.status !== filter.value) {
        return false
      }
    }
    if (categoryFilter.value !== 'ALL' && claim.category !== categoryFilter.value) return false
    if (needle) {
      const inNo = String(claim.claimNo || '').toLowerCase().includes(needle)
      const inDesc = String(claim.description || '').toLowerCase().includes(needle)
      const inEmployee = String(claim.employeeName || '').toLowerCase().includes(needle)
      if (!inNo && !inDesc && !inEmployee) return false
    }
    return true
  })
})

const STATUS_ORDER = ['APPROVED', 'PENDING', 'REJECTED', 'CANCELLED']

const statusSegments = computed(() => {
  const total = claims.value.length || 1
  return STATUS_ORDER.map((value) => ({
    value,
    label: statusLabel(value),
    count: claims.value.filter((c) => (value === 'PENDING' ? isPending(c.status) : c.status === value))
      .length
  }))
    .filter((seg) => seg.count > 0)
    .map((seg) => ({ ...seg, pct: (seg.count / total) * 100 }))
})

function formatMoney(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return '—'
  return `${num.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} CNY`
}

function formatWhen(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '—'
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(date.getFullYear())}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(
    date.getHours()
  )}:${pad(date.getMinutes())}`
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

function canReview(status) {
  return isPending(status)
}

function canEdit(status) {
  return isPending(status)
}

function canCancel(status) {
  return status === 'APPROVED' || isPending(status)
}

async function loadClaims() {
  if (!employee?.id) return
  listLoading.value = true
  try {
    await storeLoadClaims()
  } catch (error) {
    ElMessage.error(error.message || t('claim.loadError'))
  } finally {
    listLoading.value = false
  }
}

// Export the *currently filtered* rows so search / status / category filters
// apply to the downloaded file too.
function exportCsv() {
  const rows = filteredClaims.value
  if (!rows.length) {
    ElMessage.warning(t('claim.exportEmpty'))
    return
  }
  const headers = [
    t('claim.tableClaimNo'),
    ...(isManager.value ? [t('claim.tableEmployee')] : []),
    t('claim.tableCategory'),
    t('claim.tableAmount'),
    t('claim.tableStatus'),
    t('claim.tableBudgetLeft'),
    t('claim.tableDescription'),
    t('dash.thSubmitted')
  ]
  const escape = (value) => {
    const str = value == null ? '' : String(value)
    return /[",\n]/.test(str) ? `"${str.replace(/"/g, '""')}"` : str
  }
  const lines = rows.map((row) =>
    [
      row.claimNo,
      ...(isManager.value ? [row.employeeName || ''] : []),
      categoryLabel(row.category),
      Number(row.amount || 0).toFixed(2),
      statusLabel(row.status),
      Number(row.remainingBudget || 0).toFixed(2),
      row.description,
      formatWhen(row.createdAt)
    ]
      .map(escape)
      .join(',')
  )
  const csv = [headers.map(escape).join(','), ...lines].join('\r\n')
  const blob = new Blob(['\ufeff' + csv], { type: 'text/csv;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `claims-${employee?.empCode || 'export'}.csv`
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
  ElMessage.success(t('claim.exported', { count: rows.length }))
}

function openDetails(row) {
  activeClaim.value = row
  detailsVisible.value = true
}

// Pre-fill the edit form from the selected PENDING claim.
function openEdit(row) {
  editTarget.value = row
  editForm.category = row.category
  editForm.amount = Number(row.amount)
  editForm.description = row.description
  
  // Initialize attachments for editing
  editUploadingFiles.value = (row.attachments || '').split(',').filter(Boolean).map(url => ({
    url,
    preview: resolveAttachmentUrl(url),
    status: 'success',
    progress: 100
  }))
  
  editVisible.value = true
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
    editUploadingFiles.value.push(item)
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
  const item = editUploadingFiles.value[idx]
  // Only revoke if it's a blob URL (local preview)
  if (item.preview && item.preview.startsWith('blob:')) {
    URL.revokeObjectURL(item.preview)
  }
  editUploadingFiles.value.splice(idx, 1)
}

async function saveEdit() {
  const row = editTarget.value
  if (!row) return
  try {
    await editFormRef.value.validate()
  } catch {
    return
  }
  editSaving.value = true
  try {
    const attachments = editUploadingFiles.value
      .filter(f => f.status === 'success')
      .map(f => f.url)
      .join(',')

    await updateClaim(row.id, {
      category: editForm.category,
      amount: editForm.amount,
      description: editForm.description,
      attachments
    })
    ElMessage.success(t('claim.edited', { no: row.claimNo }))
    editVisible.value = false
    await loadClaims()
    // The reserved amount may have moved — refresh the sibling tabs too.
    broadcastDataChange()
  } catch (error) {
    ElMessage.error(error.message || t('claim.editError'))
  } finally {
    editSaving.value = false
  }
}

function goNewClaim() {
  router.push('/claims/new')
}

async function confirmCancel(row) {
  cancellingId.value = row.id
  try {
    await cancelClaim(row.id)
    ElMessage.success(t('claim.cancelled', { no: row.claimNo }))
    await loadClaims()
    // Notify the Dashboard / Team Budget tabs that the ledger & budget moved.
    broadcastDataChange()
  } catch (error) {
    ElMessage.error(error.message || t('claim.cancelError'))
  } finally {
    cancellingId.value = null
  }
}

function onCancel(row) {
  ElMessageBox.confirm(
    t('claim.confirmMessage', { no: row.claimNo }),
    t('claim.confirmTitle'),
    {
      type: 'warning',
      confirmButtonText: t('claim.confirmOk'),
      cancelButtonText: t('claim.confirmKeep')
    }
  )
    .then(() => confirmCancel(row))
    .catch(() => {})
}

// ---- review actions (PENDING claims only) --------------------------------
// approve = status-only (budget stays reserved); reject = refund + status.
async function confirmApprove(row) {
  approvingId.value = row.id
  try {
    await approveClaim(row.id)
    ElMessage.success(t('claim.approved', { no: row.claimNo }))
    await loadClaims()
    // Notify the Dashboard / Team Budget tabs the ledger & budget moved.
    broadcastDataChange()
  } catch (error) {
    ElMessage.error(error.message || t('claim.approveError'))
  } finally {
    approvingId.value = null
  }
}

function onApprove(row) {
  ElMessageBox.confirm(
    t('claim.approveMessage', { no: row.claimNo }),
    t('claim.approveTitle'),
    {
      type: 'success',
      confirmButtonText: t('claim.approve'),
      cancelButtonText: t('claim.confirmKeep')
    }
  )
    .then(() => confirmApprove(row))
    .catch(() => {})
}

async function confirmReject(row, reason) {
  rejectingId.value = row.id
  try {
    await rejectClaim(row.id, reason)
    ElMessage.success(t('claim.rejected', { no: row.claimNo }))
    await loadClaims()
    // Rejection refunds budget — refresh the sibling tabs too.
    broadcastDataChange()
  } catch (error) {
    ElMessage.error(error.message || t('claim.rejectError'))
  } finally {
    rejectingId.value = null
  }
}

function onReject(row) {
  // Prompt for an optional audit reason; empty value falls back server-side.
  ElMessageBox.prompt(
    t('claim.rejectMessage', { no: row.claimNo }),
    t('claim.rejectTitle'),
    {
      type: 'warning',
      inputPlaceholder: t('claim.rejectReason'),
      inputValidator: () => true,
      confirmButtonText: t('claim.reject'),
      cancelButtonText: t('claim.confirmKeep')
    }
  )
    .then(({ value }) => confirmReject(row, value))
    .catch(() => {})
}

function onEditFromDialog() {
  const row = activeClaim.value
  detailsVisible.value = false
  if (row) openEdit(row)
}

function onApproveFromDialog() {
  const row = activeClaim.value
  detailsVisible.value = false
  if (row) onApprove(row)
}

function onRejectFromDialog() {
  const row = activeClaim.value
  detailsVisible.value = false
  if (row) onReject(row)
}

function onCancelFromDialog() {
  const row = activeClaim.value
  detailsVisible.value = false
  if (row) onCancel(row)
}

let stopExternal = null

onMounted(() => {
  loadClaims()
  // Reload when another tab submits / cancels a claim.
  stopExternal = onExternalDataChange(loadClaims)
})

onUnmounted(() => {
  if (stopExternal) stopExternal()
})
</script>

<style scoped>
.mb {
  margin-bottom: 16px;
}

.title-tail {
  display: inline-flex;
  align-items: center;
  gap: 12px;
}

.found-count {
  font-size: 12px;
  font-weight: 600;
  color: var(--ec-text-faint);
}

/* ---------- toolbar ---------- */
.toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
}

.tool-search {
  flex: 1 1 260px;
  min-width: 0;
}

.tool-cat {
  flex: 0 0 auto;
  width: 190px;
}

/* ---------- status distribution meter ---------- */
.table-tile {
  overflow: hidden;
}

.ledger-bar {
  display: flex;
  height: 6px;
  margin: 0 0 14px;
  border-radius: 999px;
  overflow: hidden;
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
}

.ledger-seg {
  transition: width 0.5s var(--ec-ease-out);
}

.seg-APPROVED {
  background: #34d399;
}

.seg-PENDING,
.seg-PENDING_REVIEW {
  background: #fbbf24;
}

.seg-REJECTED {
  background: #f87171;
}

.seg-CANCELLED {
  background: #64748b;
}

/* ---------- status filter chips ---------- */
.claim-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0 0 16px;
}

.filter-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 6px 12px;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ec-text-dim);
  background: var(--ec-surface);
  border: 1px solid var(--ec-border);
  cursor: pointer;
  transition: background 0.18s ease, border-color 0.18s ease, color 0.18s ease,
    transform 0.12s var(--ec-ease);
}

.filter-chip:hover {
  background: var(--ec-surface-hover);
  border-color: var(--ec-border-strong);
  color: var(--ec-text);
}

.filter-chip:active {
  transform: scale(0.97);
}

.filter-chip.is-active {
  color: var(--ec-cobalt-bright);
  background: var(--ec-cobalt-soft);
  border-color: rgba(79, 70, 229, 0.45);
}

.filter-count {
  display: inline-grid;
  place-items: center;
  min-width: 20px;
  height: 18px;
  padding: 0 6px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  color: var(--ec-text-faint);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border-soft);
  transition: background 0.18s ease, color 0.18s ease;
}

.filter-chip.is-active .filter-count {
  color: var(--ec-cobalt-bright);
  background: rgba(79, 70, 229, 0.16);
  border-color: rgba(79, 70, 229, 0.4);
}

/* pinned Action column keeps an opaque surface so scrolled cells never overlap */
.claims-table :deep(.el-table__cell.el-table-fixed-column--right) {
  background-color: var(--ec-surface) !important;
  background-image: none !important;
  border-left: 1px solid var(--ec-border);
  z-index: 3;
}

.claims-table :deep(th.el-table__cell.el-table-fixed-column--right) {
  background-color: var(--ec-surface-muted) !important;
  border-left: 1px solid var(--ec-border);
  z-index: 4;
}

.claims-table
  :deep(.el-table__body tr:hover > td.el-table__cell.el-table-fixed-column--right) {
  background-color: var(--ec-surface-hover) !important;
}

.claims-table :deep(.col-nowrap),
.claims-table :deep(.col-nowrap .cell) {
  white-space: nowrap;
}

/* action column: inline link buttons laid out on a single tight row */
.claims-table :deep(.col-actions .cell) {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  gap: 10px;
}

.claims-table :deep(.col-actions .el-button + .el-button) {
  margin-left: 0;
}

.claims-table :deep(.col-amount .cell) {
  text-align: end;
}

.amount-cell {
  font-family: var(--ec-mono);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  font-feature-settings: 'tnum' 1;
  white-space: nowrap;
  color: var(--ec-text);
}

.status-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
}

.status-dot {
  width: 6px;
  height: 6px;
  flex: 0 0 auto;
  border-radius: 999px;
  background: currentColor;
}

/* ---------- details dialog ---------- */
.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.detail-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border-radius: var(--ec-radius-sm);
  background: var(--ec-surface-muted);
  border: 1px solid var(--ec-border);
  min-width: 0;
}

.detail-item.span-2 {
  grid-column: span 2;
}

.detail-key {
  font-size: 11px;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--ec-text-faint);
}

.detail-val {
  font-size: 14px;
  font-weight: 600;
  color: var(--ec-text);
  overflow-wrap: anywhere;
}

.detail-desc {
  font-weight: 500;
  line-height: 1.5;
  color: var(--ec-text-dim);
}

@media (max-width: 620px) {
  .tool-cat {
    width: 100%;
  }
}

.no-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* manager-only submitter column: name over department */
.emp-cell {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.emp-name {
  font-weight: 600;
  color: var(--ec-text);
}

.emp-dept {
  font-size: 11px;
  color: var(--ec-text-faint);
}

.att-badge {
  margin-top: -2px;
}

.att-badge :deep(.el-badge__content) {
  background: var(--ec-surface-muted);
  color: var(--ec-text-faint);
  border-color: var(--ec-border-soft);
  transform: scale(0.8);
}

.detail-attachments {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 4px;
}

.att-thumb {
  width: 60px;
  height: 60px;
  border-radius: 4px;
  cursor: zoom-in;
  border: 1px solid var(--ec-border);
}

/* ---------- upload ---------- */
.upload-area {
  border: 2px dashed var(--ec-border);
  border-radius: var(--ec-radius-sm);
  padding: 16px;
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
  font-size: 20px;
  color: var(--ec-text-faint);
  margin-bottom: 4px;
}

.upload-text {
  font-size: 12px;
  color: var(--ec-text-dim);
}

.upload-previews {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.preview-card {
  position: relative;
  width: 64px;
  height: 64px;
  border-radius: 6px;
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
  font-size: 16px;
}

.remove-btn {
  position: absolute;
  top: 2px;
  right: 2px;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.5);
  color: white;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 10px;
  cursor: pointer;
  z-index: 2;
}

.remove-btn:hover {
  background: rgba(0, 0, 0, 0.7);
}
</style>
