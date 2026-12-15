<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h1 class="page-title">{{ t('help.title') }}</h1>
        <p class="page-sub">{{ t('help.subtitle') }}</p>
      </div>
    </div>

    <!-- ---------- how to submit ---------- -->
    <section class="bento">
      <div v-reveal class="tile span-12 no-lift">
        <h2 class="tile-title">{{ t('help.stepsTitle') }}</h2>

        <ol class="steps">
          <li v-for="(step, i) in steps" :key="step.key" class="step">
            <span class="step-num tnum">{{ i + 1 }}</span>
            <div class="step-copy">
              <b class="step-title">{{ step.title }}</b>
              <span class="step-desc">{{ step.desc }}</span>
            </div>
          </li>
        </ol>
      </div>
    </section>

    <!-- ---------- reimbursement categories ---------- -->
    <section class="bento mt">
      <div v-reveal class="tile span-12 no-lift">
        <h2 class="tile-title">{{ t('help.categoriesTitle') }}</h2>

        <div class="cat-grid">
          <article v-for="cat in categories" :key="cat.code" class="cat-card">
            <span class="cat-dot" :style="{ background: cat.color }" aria-hidden="true"></span>
            <b class="cat-name">{{ cat.name }}</b>
            <span class="cat-desc">{{ cat.desc }}</span>
          </article>
        </div>
      </div>
    </section>

    <!-- ---------- policy + status lifecycle ---------- -->
    <section class="bento mt">
      <div v-reveal class="tile span-6 no-lift">
        <h2 class="tile-title">{{ t('help.policyTitle') }}</h2>
        <ul class="bullet-list">
          <li v-for="(line, i) in policies" :key="i" class="bullet">
            <span class="bullet-dot" aria-hidden="true"></span>
            <span>{{ line }}</span>
          </li>
        </ul>
      </div>

      <div v-reveal="{ delay: 90 }" class="tile span-6 no-lift">
        <h2 class="tile-title">{{ t('help.statusTitle') }}</h2>
        <ul class="status-list">
          <li v-for="row in statuses" :key="row.key" class="status-row">
            <el-tag :type="row.type" effect="light" round>{{ row.label }}</el-tag>
            <span class="status-desc">{{ row.desc }}</span>
          </li>
        </ul>
      </div>
    </section>

    <!-- ---------- FAQ ---------- -->
    <section class="bento mt">
      <div v-reveal class="tile span-12 no-lift">
        <h2 class="tile-title">{{ t('help.faqTitle') }}</h2>

        <el-collapse class="faq">
          <el-collapse-item v-for="faq in faqs" :key="faq.key" :title="faq.q" :name="faq.key">
            <p class="faq-a">{{ faq.a }}</p>
          </el-collapse-item>
        </el-collapse>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { vReveal } from '../utils/useScrollReveal'
import { t } from '../utils/i18n'

/**
 * Employee reimbursement guide (STAFF workspace).
 *
 * Entirely static, self-contained reference content — no backend calls and no
 * new dependencies. Category names reuse the existing `dash.cat*` labels so the
 * wording stays consistent with the dashboard, claim form and tables.
 */

const CAT_COLORS = {
  TRAVEL: '#4f46e5',
  HOTEL: '#7c3aed',
  CLIENT_MEAL: '#0ea5e9',
  EQUIPMENT: '#f59e0b'
}

const steps = computed(() => [
  { key: 'step1', title: t('help.step1Title'), desc: t('help.step1Desc') },
  { key: 'step2', title: t('help.step2Title'), desc: t('help.step2Desc') },
  { key: 'step3', title: t('help.step3Title'), desc: t('help.step3Desc') },
  { key: 'step4', title: t('help.step4Title'), desc: t('help.step4Desc') }
])

const categories = computed(() => [
  { code: 'TRAVEL', name: t('dash.catTravel'), desc: t('help.catTravelDesc'), color: CAT_COLORS.TRAVEL },
  { code: 'HOTEL', name: t('dash.catHotel'), desc: t('help.catHotelDesc'), color: CAT_COLORS.HOTEL },
  { code: 'CLIENT_MEAL', name: t('dash.catMeal'), desc: t('help.catMealDesc'), color: CAT_COLORS.CLIENT_MEAL },
  { code: 'EQUIPMENT', name: t('dash.catEquipment'), desc: t('help.catEquipmentDesc'), color: CAT_COLORS.EQUIPMENT }
])

const policies = computed(() => [
  t('help.policyLimit'),
  t('help.policyApproval'),
  t('help.policyBudget')
])

const statuses = computed(() => [
  { key: 'approved', label: t('claim.statusApproved'), type: 'success', desc: t('help.statusApprovedDesc') },
  { key: 'pending', label: t('claim.statusPending'), type: 'warning', desc: t('help.statusPendingDesc') },
  { key: 'rejected', label: t('claim.statusRejected'), type: 'danger', desc: t('help.statusRejectedDesc') },
  { key: 'cancelled', label: t('claim.statusCancelled'), type: 'info', desc: t('help.statusCancelledDesc') }
])

const faqs = computed(() => [
  { key: 'faq1', q: t('help.faq1Q'), a: t('help.faq1A') },
  { key: 'faq2', q: t('help.faq2Q'), a: t('help.faq2A') },
  { key: 'faq3', q: t('help.faq3Q'), a: t('help.faq3A') },
  { key: 'faq4', q: t('help.faq4Q'), a: t('help.faq4A') }
])
</script>

<style scoped>
.mt {
  margin-top: 16px;
}

/* ---------- steps ---------- */
.steps {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 16px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.step {
  display: flex;
  gap: 12px;
  padding: 16px;
  border-radius: 12px;
  background: rgba(79, 70, 229, 0.05);
  border: 1px solid rgba(79, 70, 229, 0.12);
}

.step-num {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  flex: 0 0 auto;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 700;
  color: #ffffff;
  background: var(--ec-cobalt);
}

.step-copy {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.step-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--ec-text);
}

.step-desc {
  font-size: 11.8px;
  line-height: 1.5;
  color: var(--ec-text-dim);
}

/* ---------- categories ---------- */
.cat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
  gap: 14px;
}

.cat-card {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 15px;
  border-radius: 12px;
  background: rgba(15, 23, 42, 0.03);
  border: 1px solid rgba(15, 23, 42, 0.06);
}

.cat-dot {
  width: 10px;
  height: 10px;
  border-radius: 999px;
}

.cat-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--ec-text);
}

.cat-desc {
  font-size: 11.5px;
  line-height: 1.5;
  color: var(--ec-text-faint);
}

/* ---------- policy bullets ---------- */
.bullet-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.bullet {
  display: flex;
  gap: 10px;
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--ec-text-dim);
}

.bullet-dot {
  width: 6px;
  height: 6px;
  flex: 0 0 auto;
  margin-top: 6px;
  border-radius: 999px;
  background: var(--ec-cobalt-bright);
}

/* ---------- status lifecycle ---------- */
.status-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.status-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.status-desc {
  font-size: 12px;
  line-height: 1.45;
  color: var(--ec-text-dim);
}

/* ---------- FAQ ---------- */
.faq {
  border-top: none;
}

.faq :deep(.el-collapse-item__header) {
  font-size: 13px;
  font-weight: 600;
  color: var(--ec-text);
}

.faq-a {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--ec-text-dim);
}
</style>
