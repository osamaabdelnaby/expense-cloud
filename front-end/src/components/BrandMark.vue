<template>
  <span class="brand-mark" :class="`brand-mark--${size}`" role="img" aria-label="Expense Cloud">
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="#ffffff"
      stroke-width="1.9"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d="M18 10h-1.26A8 8 0 1 0 9 20h9a5 5 0 0 0 0-10z" />
    </svg>
  </span>
</template>

<script setup>
// Centralised brand emblem — the exact rounded indigo-to-violet gradient cloud
// mark used on /login, reused across sidebars, headers and the favicon.
defineProps({
  size: {
    type: String,
    default: 'md',
    validator: (value) => ['sm', 'md', 'lg'].includes(value)
  }
})
</script>

<style scoped>
.brand-mark {
  display: inline-grid;
  place-items: center;
  flex: 0 0 auto;
  background: linear-gradient(140deg, #6366f1, #7c3aed);
  box-shadow: 0 12px 26px -12px rgba(99, 102, 241, 0.75);
}

.brand-mark svg {
  display: block;
}

.brand-mark--sm {
  width: 36px;
  height: 36px;
  border-radius: 11px;
}

.brand-mark--sm svg {
  width: 19px;
  height: 19px;
}

.brand-mark--md {
  width: 44px;
  height: 44px;
  border-radius: 13px;
}

.brand-mark--md svg {
  width: 23px;
  height: 23px;
}

.brand-mark--lg {
  width: 56px;
  height: 56px;
  border-radius: 16px;
}

.brand-mark--lg svg {
  width: 28px;
  height: 28px;
}
</style>
