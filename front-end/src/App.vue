<template>
  <div v-if="showChrome" class="app-shell">
    <aside class="app-sidebar">
      <div class="brand">
        <BrandMark size="sm" />
        <span class="brand-text">
          <b>Expense Cloud</b>
          <small>{{ t('app.tagline') }}</small>
        </span>
      </div>

      <nav class="app-nav" :aria-label="t('nav.overview')">
        <template v-for="item in navItems" :key="item.key">
          <router-link
            v-if="item.path"
            :to="item.path"
            class="nav-item"
            :class="{ 'is-active': item.key === activeKey }"
          >
            <span class="nav-dot" aria-hidden="true"></span>
            <span class="nav-label">{{ item.label }}</span>
            <span v-if="item.badge" class="nav-badge tnum">{{ item.badge }}</span>
          </router-link>
          <button v-else type="button" class="nav-item is-disabled" disabled>
            <span class="nav-dot" aria-hidden="true"></span>
            <span class="nav-label">{{ item.label }}</span>
          </button>
        </template>
      </nav>

      <div class="sidebar-foot">
        <!-- language switcher: EN / FR / ES / 中文 / العربية -->
        <div class="lang-switch" role="group" :aria-label="t('app.language')">
          <button
            v-for="item in LOCALES"
            :key="item.code"
            type="button"
            class="lang-opt"
            :class="{ 'is-active': locale === item.code }"
            :lang="item.code"
            :title="item.name"
            @click="setLocale(item.code)"
          >
            {{ item.label }}
          </button>
        </div>

        <div v-if="employee" class="user-card">
          <span class="user-avatar">{{ initials }}</span>
          <div class="user-meta">
            <span class="user-name">{{ employee.empName }}</span>
            <span class="user-role">{{ roleLabel }}</span>
          </div>
        </div>

        <button v-if="employee" class="signout" type="button" @click="handleLogout">
          {{ t('app.signout') }}
        </button>
      </div>
    </aside>

    <main class="app-main">
      <router-view v-slot="{ Component }">
        <transition name="route" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
  </div>

  <router-view v-else v-slot="{ Component }">
    <transition name="route" mode="out-in">
      <component :is="Component" />
    </transition>
  </router-view>

  <!-- Persistent assistant: mounted once outside <router-view> so its conversation
       and open/closed state survive navigation. Hidden on the public login route. -->
  <FloatingSpendAssistant v-if="showChrome" />
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { clearSession, getEmployee } from './utils/session'
import { claimsState, resetStore } from './utils/cloudStore'
import { clearDemoRole, isManager, refreshRole } from './utils/role'
import { LOCALES, locale, setLocale, t } from './utils/i18n'
import FloatingSpendAssistant from './components/FloatingSpendAssistant.vue'
import BrandMark from './components/BrandMark.vue'

const route = useRoute()
const router = useRouter()

// Pending claims awaiting a decision — drives the Approval Work badge. Reads the
// shared ledger, so it updates the moment a claim is submitted or reviewed.
const pendingCount = computed(
  () => claimsState.list.filter((c) => c.status === 'PENDING' || c.status === 'PENDING_REVIEW').length
)

// Role-driven navigation: Staff see the personal claim flow only, while a
// Manager / Admin additionally gets the budget, approval and governance screens.
// computed so the labels re-render the moment the language or role changes.
const navItems = computed(() => {
  const manager = isManager.value
  const items = [
    { key: 'overview', path: '/dashboard', label: t('nav.overview') },
    { key: 'myClaims', path: '/claims', label: manager ? t('claim.allClaims') : t('nav.myClaims') },
    { key: 'newClaim', path: '/claims/new', label: t('nav.newClaim') }
  ]
  if (manager) {
    items.push({ key: 'teamBudget', path: '/budget', label: t('nav.teamBudget') })
  } else {
    // Employee-only helpers — a personal spending summary and a static
    // reimbursement guide. Neither exposes org-wide or approval data.
    items.push(
      { key: 'mySpending', path: '/my-spending', label: t('nav.mySpending') },
      { key: 'help', path: '/help', label: t('nav.help') }
    )
  }
  items.push({ key: 'settings', path: '/settings', label: t('nav.settings') })
  if (manager) {
    items.push(
      { key: 'intelligence', path: '/intelligence', label: t('nav.intelligence') },
      { key: 'workflows', path: '/workflows', label: t('nav.workflows'), badge: pendingCount.value },
      { key: 'forecasting', path: '/budget-forecasting', label: t('nav.forecasting') },
      { key: 'compliance', path: '/compliance-audit', label: t('nav.compliance') },
      { key: 'settlements', path: '/settlements', label: t('nav.settlements') }
    )
  }
  return items
})

const employee = ref(getEmployee())
const showChrome = computed(() => route.path !== '/login')

// Each route declares its nav key in meta.nav so exactly one tab highlights.
const activeKey = computed(() => route.meta.nav || 'overview')

const initials = computed(() => {
  const name = (employee.value?.empName || '').trim()
  if (name) {
    const parts = name.split(/\s+/).slice(0, 2)
    return parts.map((part) => part.charAt(0)).join('').toUpperCase()
  }
  return (employee.value?.empCode || 'EC').slice(0, 2).toUpperCase()
})

const roleLabel = computed(() =>
  isManager.value ? t('app.roleManager') : t('app.roleStaff')
)

// localStorage is not reactive, so refresh the cached employee + resolved role on
// every navigation (covers sign-in, account switch and the demo role toggle).
watch(
  () => route.fullPath,
  () => {
    employee.value = getEmployee()
    refreshRole()
  }
)

function handleLogout() {
  clearSession()
  clearDemoRole()
  resetStore()
  ElMessage.success(t('app.signedOut'))
  router.push('/login')
}
</script>

<style scoped>
.app-shell {
  display: flex;
  align-items: stretch;
  min-height: 100vh;
}

/* ---------- deep indigo sidebar ---------- */
.app-sidebar {
  position: sticky;
  top: 0;
  align-self: flex-start;
  flex: 0 0 264px;
  width: 264px;
  height: 100vh;
  display: flex;
  flex-direction: column;
  padding: 20px 16px 18px;
  color: var(--ec-sidebar-text);
  background:
    radial-gradient(120% 60% at 0% 0%, rgba(129, 140, 248, 0.35), transparent 60%),
    linear-gradient(180deg, var(--ec-sidebar) 0%, var(--ec-sidebar-2) 100%);
  border-inline-end: 1px solid rgba(255, 255, 255, 0.07);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 4px 6px 22px;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
  min-width: 0;
}

.brand-text b {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: -0.01em;
  color: #ffffff;
}

.brand-text small {
  font-family: var(--ec-mono);
  font-size: 9.5px;
  letter-spacing: 0.18em;
  text-transform: uppercase;
  color: var(--ec-sidebar-dim);
}

.app-nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 1 1 auto;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 10px 12px;
  border-radius: 10px;
  font-size: 13.5px;
  font-weight: 500;
  text-align: start;
  text-decoration: none;
  cursor: pointer;
  color: var(--ec-sidebar-dim);
  background: transparent;
  border: 1px solid transparent;
  transition: background 0.16s ease, color 0.16s ease, border-color 0.16s ease,
    transform 0.18s var(--ec-ease-out);
}

.nav-item:hover {
  color: #ffffff;
  background: rgba(255, 255, 255, 0.08);
  transform: translateX(2px);
}

[dir='rtl'] .nav-item:hover {
  transform: translateX(-2px);
}

.nav-item:active {
  transform: scale(0.98);
}

.nav-item.is-active {
  color: #ffffff;
  background: rgba(255, 255, 255, 0.14);
  border-color: rgba(255, 255, 255, 0.2);
}

.nav-item.is-active:hover {
  transform: none;
}

.nav-dot {
  width: 6px;
  height: 6px;
  flex: 0 0 auto;
  border-radius: 999px;
  background: currentColor;
  opacity: 0.45;
  transition: opacity 0.16s ease, box-shadow 0.16s ease;
}

.nav-item.is-active .nav-dot {
  opacity: 1;
  background: #c7d2fe;
  box-shadow: 0 0 9px #a5b4fc;
}

.nav-label {
  flex: 1 1 auto;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* pending-review counter on the Approval Work tab */
.nav-badge {
  flex: 0 0 auto;
  min-width: 18px;
  height: 18px;
  padding: 0 6px;
  border-radius: 999px;
  font-family: var(--ec-mono);
  font-size: 10.5px;
  font-weight: 700;
  line-height: 18px;
  text-align: center;
  color: #ffffff;
  background: var(--ec-cobalt);
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.08);
}

.nav-item.is-disabled {
  opacity: 0.42;
  cursor: not-allowed;
}

.nav-item.is-disabled:hover {
  transform: none;
  background: transparent;
  color: var(--ec-sidebar-dim);
}

/* ---------- sidebar footer ---------- */
.sidebar-foot {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 16px;
}

.lang-switch {
  display: inline-flex;
  flex-wrap: wrap;
  gap: 2px;
  padding: 3px;
  border-radius: 999px;
  align-self: flex-start;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.13);
}

.lang-opt {
  padding: 5px 10px;
  border: none;
  border-radius: 999px;
  font-family: var(--ec-mono);
  font-size: 11px;
  font-weight: 600;
  line-height: 1.4;
  white-space: nowrap;
  cursor: pointer;
  color: var(--ec-sidebar-dim);
  background: transparent;
  transition: color 0.16s ease, background 0.16s ease, transform 0.16s var(--ec-ease-out);
}

.lang-opt:hover {
  color: #ffffff;
  background: rgba(255, 255, 255, 0.12);
}

.lang-opt:active {
  transform: scale(0.95);
}

.lang-opt.is-active {
  color: #312e81;
  background: #e0e7ff;
}

.user-card {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.09);
  border: 1px solid rgba(255, 255, 255, 0.13);
}

.user-avatar {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  flex: 0 0 auto;
  border-radius: 10px;
  font-family: var(--ec-mono);
  font-size: 12.5px;
  font-weight: 700;
  color: #312e81;
  background: linear-gradient(140deg, #e0e7ff, #c7d2fe);
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
  min-width: 0;
  flex: 1 1 auto;
}

.user-name {
  font-size: 13px;
  font-weight: 600;
  color: #ffffff;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.user-role {
  font-family: var(--ec-mono);
  font-size: 9.5px;
  letter-spacing: 0.1em;
  text-transform: uppercase;
  color: var(--ec-sidebar-dim);
}

.signout {
  width: 100%;
  padding: 9px 12px;
  border-radius: 10px;
  font-family: var(--ec-mono);
  font-size: 10.5px;
  font-weight: 600;
  letter-spacing: 0.1em;
  text-transform: uppercase;
  cursor: pointer;
  color: var(--ec-sidebar-dim);
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.12);
  transition: background 0.16s ease, border-color 0.16s ease, color 0.16s ease,
    transform 0.16s var(--ec-ease-out);
}

.signout:hover {
  color: #fecaca;
  border-color: rgba(248, 113, 113, 0.45);
  background: rgba(248, 113, 113, 0.16);
}

.signout:active {
  transform: scale(0.97);
}

.app-main {
  position: relative;
  flex: 1 1 auto;
  min-width: 0;
  /* ambient canvas: the misty periwinkle skyline pinned to the upper-right over
     low-contrast indigo wave contours and soft indigo/violet glows — the same
     light SaaS family as the /login stage. The column paints no solid fill so the
     lavender body canvas reads through it. */
  background-image:
    url('./assets/skyline.svg'),
    url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='1600' height='1000' viewBox='0 0 1600 1000'%3E%3Cg fill='none' stroke='%236366f1' stroke-opacity='0.08' stroke-width='1.4'%3E%3Cpath d='M-120 210 C 320 90 760 340 1200 170 S 1700 260 1820 180'/%3E%3Cpath d='M-120 360 C 340 240 780 490 1220 320 S 1720 410 1820 330'/%3E%3Cpath d='M-120 640 C 320 520 760 770 1200 600 S 1700 690 1820 610'/%3E%3Cpath d='M-120 790 C 340 670 780 920 1220 750 S 1720 840 1820 760'/%3E%3C/g%3E%3C/svg%3E"),
    radial-gradient(1150px 640px at 12% -10%, rgba(139, 124, 255, 0.16), transparent 62%),
    radial-gradient(980px 560px at 104% 34%, rgba(124, 58, 237, 0.12), transparent 64%);
  background-repeat: no-repeat;
  background-position:
    104% -6%,
    center,
    12% -10%,
    104% 34%;
  background-size:
    min(820px, 70%) auto,
    cover,
    auto,
    auto;
  /* skyline scrolls with the page (top-anchored); contours + glows stay fixed */
  background-attachment: scroll, fixed, fixed, fixed;
}

/* mirror the skyline + washes so the tint stays on the leading edge under RTL */
[dir='rtl'] .app-main {
  background-position:
    -4% -6%,
    center,
    88% -10%,
    -4% 34%;
  background-image:
    url('./assets/skyline.svg'),
    url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='1600' height='1000' viewBox='0 0 1600 1000'%3E%3Cg fill='none' stroke='%236366f1' stroke-opacity='0.08' stroke-width='1.4'%3E%3Cpath d='M-120 210 C 320 90 760 340 1200 170 S 1700 260 1820 180'/%3E%3Cpath d='M-120 360 C 340 240 780 490 1220 320 S 1720 410 1820 330'/%3E%3Cpath d='M-120 640 C 320 520 760 770 1200 600 S 1700 690 1820 610'/%3E%3Cpath d='M-120 790 C 340 670 780 920 1220 750 S 1720 840 1820 760'/%3E%3C/g%3E%3C/svg%3E"),
    radial-gradient(1150px 640px at 88% -10%, rgba(139, 124, 255, 0.16), transparent 62%),
    radial-gradient(980px 560px at -4% 34%, rgba(124, 58, 237, 0.12), transparent 64%);
}

/* page-to-page route transition */
.route-enter-active {
  transition: opacity 0.26s var(--ec-ease-out), transform 0.26s var(--ec-ease-out);
}

.route-leave-active {
  transition: opacity 0.14s ease, transform 0.14s ease;
}

.route-enter-from {
  opacity: 0;
  transform: translateY(8px);
}

.route-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

@media (max-width: 900px) {
  .app-shell {
    flex-direction: column;
  }

  /* the sidebar collapses into a slim header: brand row, a single scrollable
     nav row, then language + user + sign-out packed onto one tidy line */
  .app-sidebar {
    position: static;
    flex: none;
    width: 100%;
    height: auto;
    padding: 10px 14px 12px;
    border-inline-end: none;
    border-bottom: 1px solid rgba(255, 255, 255, 0.07);
  }

  .brand {
    gap: 9px;
    padding: 2px 2px 8px;
  }

  .brand-text b {
    font-size: 13px;
  }

  /* nav stays on a single horizontally-scrollable row instead of wrapping
     into a tall stack of links */
  .app-nav {
    flex-direction: row;
    flex-wrap: nowrap;
    flex: 0 0 auto;
    gap: 6px;
    margin-bottom: 9px;
    padding-bottom: 2px;
    overflow-x: auto;
    -webkit-overflow-scrolling: touch;
    scrollbar-width: none;
  }

  .app-nav::-webkit-scrollbar {
    display: none;
  }

  .nav-item {
    flex: 0 0 auto;
    gap: 0;
    padding: 7px 11px;
    font-size: 12.5px;
  }

  .nav-dot {
    display: none;
  }

  /* footer: language switcher + user profile + sign-out on one compact row */
  .sidebar-foot {
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: 0;
  }

  .lang-switch {
    flex: 0 0 auto;
    flex-wrap: nowrap;
  }

  .lang-opt {
    padding: 4px 8px;
    font-size: 10.5px;
  }

  .user-card {
    flex: 1 1 auto;
    min-width: 0;
    padding: 6px 10px;
  }

  .user-avatar {
    width: 28px;
    height: 28px;
    border-radius: 8px;
    font-size: 11px;
  }

  .user-role {
    display: none;
  }

  .signout {
    flex: 0 0 auto;
    width: auto;
    padding: 7px 12px;
  }
}
</style>
