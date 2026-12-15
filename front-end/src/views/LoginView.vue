<template>
  <div class="login-page">
    <!-- ===== silk ribbon waves (upper-left quadrant) ===== -->
    <svg
      class="ribbons ribbons--upper"
      viewBox="0 0 1440 900"
      preserveAspectRatio="xMidYMid slice"
      aria-hidden="true"
      focusable="false"
    >
      <defs>
        <linearGradient id="ecRibbonA" x1="0" y1="0" x2="1" y2="0.7">
          <stop offset="0" stop-color="#c7d2fe" stop-opacity="0.72" />
          <stop offset="1" stop-color="#7c3aed" stop-opacity="0.05" />
        </linearGradient>
        <linearGradient id="ecRibbonB" x1="0" y1="1" x2="1" y2="0">
          <stop offset="0" stop-color="#ffffff" stop-opacity="0.8" />
          <stop offset="1" stop-color="#a5b4fc" stop-opacity="0.04" />
        </linearGradient>
      </defs>
      <path
        d="M -120 250 C 260 90, 640 400, 960 240 C 1180 130, 1380 250, 1580 170 L 1580 440 C 1380 520, 1180 400, 960 510 C 640 670, 260 360, -120 510 Z"
        fill="url(#ecRibbonA)"
      />
      <path
        d="M -120 110 C 300 -30, 700 240, 1040 90 C 1260 -10, 1420 80, 1580 10 L 1580 150 C 1420 220, 1260 130, 1040 230 C 700 380, 300 110, -120 250 Z"
        fill="url(#ecRibbonB)"
      />
    </svg>

    <!-- ===== silk ribbon waves (lower-right quadrant) ===== -->
    <svg
      class="ribbons ribbons--lower"
      viewBox="0 0 1440 900"
      preserveAspectRatio="xMidYMid slice"
      aria-hidden="true"
      focusable="false"
    >
      <defs>
        <linearGradient id="ecRibbonC" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stop-color="#a78bfa" stop-opacity="0.05" />
          <stop offset="1" stop-color="#7c3aed" stop-opacity="0.26" />
        </linearGradient>
        <linearGradient id="ecRibbonD" x1="0" y1="1" x2="1" y2="0">
          <stop offset="0" stop-color="#4f46e5" stop-opacity="0.22" />
          <stop offset="1" stop-color="#c7d2fe" stop-opacity="0.03" />
        </linearGradient>
      </defs>
      <path
        d="M -120 650 C 260 510, 640 810, 980 630 C 1200 515, 1400 650, 1580 570 L 1580 800 C 1400 880, 1200 790, 980 890 C 640 1040, 260 750, -120 890 Z"
        fill="url(#ecRibbonC)"
      />
      <path
        d="M -120 770 C 320 650, 700 930, 1060 750 C 1280 640, 1440 750, 1580 690 L 1580 980 L -120 980 Z"
        fill="url(#ecRibbonD)"
      />
    </svg>

    <!-- ===== left quadrant: orbital telemetry ===== -->
    <div class="telemetry" aria-hidden="true">
      <div class="orbit orbit--1">
        <svg class="orbit-ring" viewBox="0 0 400 400" focusable="false">
          <ellipse
            cx="200"
            cy="200"
            rx="197"
            ry="197"
            fill="none"
            stroke="rgba(255, 255, 255, 0.95)"
            stroke-width="2.5"
            vector-effect="non-scaling-stroke"
          />
          <ellipse
            cx="200"
            cy="200"
            rx="150"
            ry="150"
            fill="none"
            stroke="rgba(99, 102, 241, 0.38)"
            stroke-width="1.6"
            vector-effect="non-scaling-stroke"
          />
        </svg>
        <span class="orbit-spin"><span class="orbit-node"></span></span>
      </div>

      <div class="orbit orbit--2">
        <svg class="orbit-ring" viewBox="0 0 400 400" focusable="false">
          <ellipse
            cx="200"
            cy="200"
            rx="197"
            ry="197"
            fill="none"
            stroke="rgba(255, 255, 255, 0.9)"
            stroke-width="2"
            vector-effect="non-scaling-stroke"
          />
          <ellipse
            cx="200"
            cy="200"
            rx="128"
            ry="128"
            fill="none"
            stroke="rgba(124, 58, 237, 0.34)"
            stroke-width="1.4"
            vector-effect="non-scaling-stroke"
          />
        </svg>
        <span class="orbit-spin orbit-spin--reverse">
          <span class="orbit-node orbit-node--violet"></span>
        </span>
      </div>
    </div>

    <!-- ===== left quadrant: frosted-glass metric badges ===== -->
    <div class="badges" aria-hidden="true">
      <span class="badge badge--analytics">
        <svg
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="1.9"
          stroke-linecap="round"
          stroke-linejoin="round"
        >
          <path d="M3.5 20h17" />
          <path d="M6.5 20v-6.5" />
          <path d="M12 20V9" />
          <path d="M17.5 20V4.5" />
        </svg>
      </span>

      <span class="badge badge--pie">
        <svg
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="1.9"
          stroke-linecap="round"
          stroke-linejoin="round"
        >
          <circle cx="12" cy="12" r="8.5" />
          <path d="M12 3.5V12l7.4 4.2" />
        </svg>
      </span>

      <span class="badge badge--shield">
        <svg
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="1.9"
          stroke-linecap="round"
          stroke-linejoin="round"
        >
          <path d="M12 3l7.5 3v6.2c0 4.6-3.1 7.6-7.5 9.1-4.4-1.5-7.5-4.5-7.5-9.1V6z" />
          <path d="M9 12.2l2.1 2.1 4.2-4.3" />
        </svg>
      </span>
    </div>

    <!-- ===== right quadrant: financial bar silhouette ===== -->
    <div class="bars" aria-hidden="true">
      <span class="bar" style="--h: 34%"></span>
      <span class="bar" style="--h: 46%"></span>
      <span class="bar" style="--h: 40%"></span>
      <span class="bar" style="--h: 58%"></span>
      <span class="bar" style="--h: 52%"></span>
      <span class="bar" style="--h: 72%"></span>
      <span class="bar" style="--h: 64%"></span>
      <span class="bar" style="--h: 88%"></span>
    </div>

    <!-- ===== central authentication card ===== -->
    <div class="login-card">
      <div class="brand-block">
        <BrandMark size="lg" />
        <h1>Expense Cloud</h1>
        <p>Corporate Expense Reimbursement &amp; Budget Control</p>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        @submit.prevent="onSubmit"
      >
        <el-form-item label="Employee Code" prop="empCode">
          <el-input v-model="form.empCode" placeholder="e.g. EMP001" clearable size="large">
            <template #prefix>
              <svg
                class="field-icon"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="1.9"
                stroke-linecap="round"
                stroke-linejoin="round"
                aria-hidden="true"
              >
                <circle cx="12" cy="8" r="3.4" />
                <path d="M5 19.5a7 7 0 0 1 14 0" />
              </svg>
            </template>
          </el-input>
        </el-form-item>

        <el-form-item label="Password" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="123456"
            show-password
            size="large"
            @keyup.enter="onSubmit"
          >
            <template #prefix>
              <svg
                class="field-icon"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="1.9"
                stroke-linecap="round"
                stroke-linejoin="round"
                aria-hidden="true"
              >
                <rect x="4.5" y="10.5" width="15" height="9.5" rx="2.4" />
                <path d="M8 10.5V8a4 4 0 0 1 8 0v2.5" />
              </svg>
            </template>
          </el-input>
        </el-form-item>

        <el-button
          type="primary"
          size="large"
          :loading="loading"
          class="submit-btn"
          @click="onSubmit"
        >
          <svg
            v-if="!loading"
            class="btn-icon"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <path d="M10 17l5-5-5-5" />
            <path d="M15 12H3" />
          </svg>
          Sign in
        </el-button>
      </el-form>

      <div class="divider"><span>One-click demo login</span></div>

      <div class="demo-grid">
        <button class="demo-tile" type="button" @click="demoLogin('EMP001', '123456')">
          <span class="demo-head">
            <span class="demo-badge demo-badge--staff" aria-hidden="true">
              <svg
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="1.9"
                stroke-linecap="round"
                stroke-linejoin="round"
              >
                <circle cx="9" cy="8" r="3.2" />
                <path d="M3.6 19.5a5.5 5.5 0 0 1 10.8 0" />
                <path d="M16.4 5.4a3.2 3.2 0 0 1 0 5.2" />
                <path d="M17.6 14.4a5.5 5.5 0 0 1 2.8 5.1" />
              </svg>
            </span>
            <span class="demo-role">Staff</span>
          </span>
          <span class="demo-code tnum">EMP001</span>
          <span class="demo-sub">Claim submission &amp; receipt scanner</span>
          <span class="demo-limit">Limit <b class="tnum">2,000</b> CNY</span>
        </button>

        <button class="demo-tile" type="button" @click="demoLogin('MGR001', '123456')">
          <span class="demo-head">
            <span class="demo-badge demo-badge--manager" aria-hidden="true">
              <svg
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="1.9"
                stroke-linecap="round"
                stroke-linejoin="round"
              >
                <path d="M12 3.4l2.7 5.4 6 .9-4.3 4.2 1 5.9L12 16.9l-5.4 2.9 1-5.9L3.3 9.7l6-.9z" />
              </svg>
            </span>
            <span class="demo-role">Manager</span>
          </span>
          <span class="demo-code tnum">MGR001</span>
          <span class="demo-sub">Approval review &amp; budget oversight</span>
          <span class="demo-limit">Limit <b class="tnum">10,000</b> CNY</span>
        </button>
      </div>

      <p class="demo-note">Tap a role to sign in instantly — credentials are filled for you.</p>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '../api/auth'
import { saveSession } from '../utils/session'
import { clearDemoRole } from '../utils/role'
import BrandMark from '../components/BrandMark.vue'

const router = useRouter()
const formRef = ref()
const loading = ref(false)

const form = reactive({
  empCode: 'EMP001',
  password: '123456'
})

const rules = {
  empCode: [{ required: true, message: 'Employee code is required', trigger: 'blur' }],
  password: [{ required: true, message: 'Password is required', trigger: 'blur' }]
}

async function submit(empCode, password) {
  loading.value = true
  try {
    // LoginVO { token, employee }
    const data = await login({ empCode, password })
    // A fresh sign-in is the source of truth: drop any demo role override so the
    // UI follows the real account role from here on.
    clearDemoRole()
    saveSession(data.token, data.employee)
    ElMessage.success(`Welcome back, ${data.employee.empName}`)
    router.push('/dashboard')
  } catch (error) {
    ElMessage.error(error.message || 'Login failed')
  } finally {
    loading.value = false
  }
}

function onSubmit() {
  formRef.value.validate((valid) => {
    if (valid) {
      submit(form.empCode, form.password)
    }
  })
}

function demoLogin(empCode, password) {
  form.empCode = empCode
  form.password = password
  submit(empCode, password)
}
</script>

<style scoped>
/* ============================================================
   Login — executive fintech SaaS stage
   (lavender→periwinkle canvas · silk ribbon waves · orbital
    telemetry · frosted metric badges · financial bar silhouette)
   ============================================================ */
.login-page {
  position: relative;
  isolation: isolate;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 24px;
  overflow: hidden;
  color: var(--ec-text);
  background-color: #f4f6ff;
  /* diffused quadrant glows over the diagonal lavender→periwinkle canvas */
  background-image:
    radial-gradient(760px 560px at 10% 6%, rgba(139, 124, 255, 0.34), transparent 62%),
    radial-gradient(820px 600px at 92% 96%, rgba(124, 58, 237, 0.24), transparent 64%),
    linear-gradient(135deg, #e9e4ff 0%, #f4f6ff 52%, #dcd6ff 100%);
}

/* ---------------- silk ribbon waves ---------------- */
.ribbons {
  position: absolute;
  inset: -8%;
  z-index: 0;
  pointer-events: none;
  will-change: transform;
}

.ribbons--upper {
  animation: ribbon-drift-a 22s ease-in-out infinite alternate;
}

.ribbons--lower {
  animation: ribbon-drift-b 19s ease-in-out infinite alternate;
}

@keyframes ribbon-drift-a {
  from {
    transform: translate3d(-40px, -24px, 0);
    opacity: 0.92;
  }
  to {
    transform: translate3d(40px, 24px, 0);
    opacity: 1;
  }
}

@keyframes ribbon-drift-b {
  from {
    transform: translate3d(36px, 22px, 0);
    opacity: 1;
  }
  to {
    transform: translate3d(-36px, -20px, 0);
    opacity: 0.9;
  }
}

/* ---------------- orbital telemetry ---------------- */
.telemetry {
  position: absolute;
  inset: 0;
  z-index: 0;
  pointer-events: none;
}

.orbit {
  position: absolute;
  width: 400px;
  height: 400px;
}

.orbit--1 {
  top: 3%;
  left: -4%;
  transform: rotate(-16deg) scaleX(1.5);
}

.orbit--2 {
  top: 42%;
  left: 6%;
  width: 300px;
  height: 300px;
  transform: rotate(14deg) scaleX(1.45);
}

.orbit-ring {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.orbit-spin {
  position: absolute;
  inset: 0;
  will-change: transform;
  animation: orbit-spin 16s linear infinite;
}

.orbit-spin--reverse {
  animation-duration: 21s;
  animation-direction: reverse;
}

@keyframes orbit-spin {
  from {
    transform: rotate(0deg);
  }
  to {
    transform: rotate(360deg);
  }
}

.orbit-node {
  position: absolute;
  top: 50%;
  left: 98.5%;
  width: 11px;
  height: 11px;
  margin: -5.5px 0 0 -5.5px;
  border-radius: 50%;
  background: #6366f1;
  box-shadow: 0 0 14px 4px rgba(99, 102, 241, 0.5), 0 0 0 3px rgba(255, 255, 255, 0.7);
}

.orbit-node--violet {
  background: #7c3aed;
  box-shadow: 0 0 14px 4px rgba(124, 58, 237, 0.45), 0 0 0 3px rgba(255, 255, 255, 0.65);
}

/* ---------------- frosted-glass metric badges ---------------- */
.badges {
  position: absolute;
  inset: 0;
  z-index: 1;
  pointer-events: none;
}

.badge {
  position: absolute;
  display: grid;
  place-items: center;
  width: 58px;
  height: 58px;
  border-radius: 14px;
  color: var(--ec-cobalt);
  background: rgba(255, 255, 255, 0.55);
  border: 1px solid rgba(255, 255, 255, 0.75);
  box-shadow: 0 14px 30px -14px rgba(79, 70, 229, 0.55);
  -webkit-backdrop-filter: blur(8px);
  backdrop-filter: blur(8px);
  will-change: transform;
  animation: badge-levitate 7s ease-in-out infinite alternate;
}

.badge svg {
  width: 24px;
  height: 24px;
}

.badge--analytics {
  top: 15%;
  left: 13%;
}

.badge--pie {
  top: 44%;
  left: 6.5%;
  animation-duration: 8.5s;
  animation-delay: -2.5s;
}

.badge--shield {
  top: 70%;
  left: 14%;
  animation-duration: 6.5s;
  animation-delay: -4.5s;
}

@keyframes badge-levitate {
  from {
    transform: translate3d(0, -6px, 0);
  }
  to {
    transform: translate3d(0, 6px, 0);
  }
}

/* ---------------- financial bar silhouette ---------------- */
.bars {
  position: absolute;
  right: 4%;
  bottom: 9%;
  z-index: 0;
  display: flex;
  align-items: flex-end;
  gap: 14px;
  height: 40vh;
  pointer-events: none;
}

.bar {
  width: 24px;
  height: var(--h);
  border-radius: 10px 10px 5px 5px;
  background: linear-gradient(180deg, rgba(129, 140, 248, 0.24), rgba(124, 58, 237, 0.14));
  border: 1px solid rgba(255, 255, 255, 0.5);
  transform-origin: bottom;
  will-change: transform;
  animation: bar-breathe 6.5s ease-in-out infinite alternate;
}

.bar:nth-child(1) {
  animation-duration: 7.5s;
  animation-delay: -0.4s;
}

.bar:nth-child(2) {
  animation-duration: 6.8s;
  animation-delay: -1.6s;
}

.bar:nth-child(3) {
  animation-duration: 8.2s;
  animation-delay: -2.8s;
}

.bar:nth-child(4) {
  animation-duration: 6.2s;
  animation-delay: -3.9s;
}

.bar:nth-child(5) {
  animation-duration: 7.9s;
  animation-delay: -0.9s;
}

.bar:nth-child(6) {
  animation-duration: 6.6s;
  animation-delay: -2.1s;
}

.bar:nth-child(7) {
  animation-duration: 8.6s;
  animation-delay: -3.3s;
}

.bar:nth-child(8) {
  animation-duration: 7.1s;
  animation-delay: -1.2s;
}

@keyframes bar-breathe {
  from {
    transform: scaleY(0.82);
    opacity: 0.7;
  }
  to {
    transform: scaleY(1.06);
    opacity: 1;
  }
}

/* ============================================================
   Central authentication card
   ============================================================ */
.login-card {
  position: relative;
  z-index: 2;
  width: 440px;
  max-width: 100%;
  padding: 38px 34px 30px;
  overflow: hidden;
  background: #ffffff;
  border: 1px solid rgba(99, 102, 241, 0.12);
  border-radius: 24px;
  box-shadow: 0 1px 2px rgba(23, 26, 38, 0.04), 0 24px 60px rgba(79, 70, 229, 0.12);
  animation: login-card-in 0.42s var(--ec-ease-out) both;
}

/* indigo hairline along the top edge of the panel */
.login-card::before {
  content: '';
  position: absolute;
  left: 30px;
  right: 30px;
  top: 0;
  height: 2px;
  border-radius: 2px;
  background: linear-gradient(90deg, transparent, rgba(99, 102, 241, 0.6), transparent);
}

@keyframes login-card-in {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}

/* ---------------- brand identity header ---------------- */
.brand-block {
  text-align: center;
  margin-bottom: 26px;
}

.brand-block h1 {
  margin: 16px 0 6px;
  font-size: 25px;
  font-weight: 700;
  letter-spacing: -0.025em;
  color: var(--ec-text);
}

.brand-block p {
  margin: 0 auto;
  max-width: 320px;
  font-size: 12.5px;
  line-height: 1.5;
  color: var(--ec-text-dim);
}

/* ---------------- form controls ---------------- */
.login-card :deep(.el-form-item__label) {
  padding-bottom: 6px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--ec-text);
}

.login-card :deep(.el-input__wrapper) {
  padding: 6px 12px;
  border-radius: 12px;
  background-color: #f4f6fa;
  box-shadow: 0 0 0 1px rgba(99, 102, 241, 0.1) inset;
  transition: background-color 0.2s var(--ec-ease-out), box-shadow 0.2s var(--ec-ease-out);
}

.login-card :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px rgba(99, 102, 241, 0.32) inset;
}

.login-card :deep(.el-input__wrapper.is-focus) {
  background-color: #ffffff;
  box-shadow: 0 0 0 1px var(--ec-cobalt) inset, 0 0 0 3px rgba(99, 102, 241, 0.18);
}

.login-card :deep(.el-input__prefix) {
  color: var(--ec-cobalt);
}

.login-card :deep(.el-input__inner) {
  font-size: 14.5px;
  color: var(--ec-text);
}

.field-icon {
  width: 16px;
  height: 16px;
}

/* ---------------- primary call to action ---------------- */
.submit-btn {
  width: 100%;
  height: 46px;
  margin-top: 6px;
  border-radius: 12px;
  font-size: 14.5px;
  font-weight: 600;
  transition: transform 0.18s var(--ec-ease-out), box-shadow 0.22s var(--ec-ease-out);
}

.login-card .submit-btn.el-button,
.login-card .submit-btn.el-button:hover,
.login-card .submit-btn.el-button:focus {
  border: none;
  color: #ffffff;
  background: linear-gradient(90deg, #5b46f6, #7c3aed);
}

.login-card .submit-btn.el-button {
  box-shadow: 0 12px 26px -14px rgba(91, 70, 246, 0.85);
}

.login-card .submit-btn.el-button:hover:not(.is-loading) {
  transform: translateY(-2px);
  box-shadow: 0 18px 34px -16px rgba(91, 70, 246, 0.95);
}

.login-card .submit-btn.el-button:active {
  transform: translateY(0) scale(0.99);
}

.submit-btn:focus-visible {
  outline: none;
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.32);
}

.btn-icon {
  width: 17px;
  height: 17px;
  margin-right: 7px;
}

/* ---------------- divider ---------------- */
.divider {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 22px 0 16px;
  font-family: var(--ec-mono);
  font-size: 10.5px;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: var(--ec-text-faint);
}

.divider::before,
.divider::after {
  content: '';
  flex: 1;
  height: 1px;
  background: var(--ec-border);
}

/* ---------------- one-click demo role cards ---------------- */
.demo-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.demo-tile {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 15px 16px;
  text-align: left;
  cursor: pointer;
  border-radius: 16px;
  background: var(--ec-surface-2);
  border: 1px solid var(--ec-border);
  color: var(--ec-text);
  transition: border-color 0.2s var(--ec-ease-out), background 0.2s var(--ec-ease-out),
    box-shadow 0.24s var(--ec-ease-out), transform 0.22s var(--ec-ease-out);
}

.demo-tile:hover {
  border-color: rgba(99, 102, 241, 0.5);
  background: #ffffff;
  box-shadow: 0 0 0 1px rgba(99, 102, 241, 0.2), 0 18px 34px -18px rgba(79, 70, 229, 0.55);
  transform: translateY(-3px);
}

.demo-tile:active {
  transform: translateY(0) scale(0.98);
}

.demo-tile:focus-visible {
  outline: none;
  border-color: rgba(99, 102, 241, 0.7);
  box-shadow: 0 0 0 3px rgba(99, 102, 241, 0.28);
}

.demo-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.demo-badge {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border-radius: 8px;
}

.demo-badge svg {
  width: 15px;
  height: 15px;
}

.demo-badge--staff {
  color: var(--ec-cobalt);
  background: rgba(99, 102, 241, 0.12);
}

.demo-badge--manager {
  color: var(--ec-violet);
  background: rgba(124, 58, 237, 0.12);
}

.demo-role {
  font-family: var(--ec-mono);
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.1em;
  text-transform: uppercase;
  color: var(--ec-cobalt);
}

.demo-code {
  font-family: var(--ec-mono);
  font-size: 16px;
  font-weight: 700;
  color: var(--ec-text);
}

.demo-sub {
  font-size: 11.5px;
  line-height: 1.4;
  color: var(--ec-text-dim);
}

.demo-limit {
  margin-top: 2px;
  font-size: 12px;
  color: var(--ec-text-dim);
}

.demo-limit b {
  color: var(--ec-cobalt);
}

.demo-note {
  margin: 14px 0 0;
  text-align: center;
  font-size: 11.5px;
  line-height: 1.5;
  color: var(--ec-text-faint);
}

/* ---- reduced motion: keep the composition, pause every animation ---- */
@media (prefers-reduced-motion: reduce) {
  .ribbons,
  .orbit-spin,
  .badge,
  .bar,
  .login-card {
    animation: none;
  }

  .badge {
    transform: translate3d(0, 0, 0);
  }

  .bar {
    transform: scaleY(1);
    opacity: 0.9;
  }

  .demo-tile:hover,
  .login-card .submit-btn.el-button:hover:not(.is-loading) {
    transform: none;
  }
}

/* ---- narrow viewports: drop the side composition ---- */
@media (max-width: 1100px) {
  .telemetry,
  .badges,
  .bars {
    display: none;
  }
}

/* ---- narrow viewports ---- */
@media (max-width: 460px) {
  .login-page {
    padding: 20px 14px;
  }

  .login-card {
    padding: 28px 20px 24px;
  }

  .brand-block h1 {
    font-size: 22px;
  }

  .demo-grid {
    grid-template-columns: 1fr;
  }
}
</style>
