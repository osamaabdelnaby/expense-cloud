import { onUnmounted, ref, watch } from 'vue'

/**
 * Tween a numeric readout toward its source value with requestAnimationFrame.
 * Pair the result with `font-variant-numeric: tabular-nums` so figures animate
 * cleanly without horizontal jitter. Fires once on mount (0 → value) and again
 * whenever the source changes, always rolling from the previous value.
 *
 * @param {Function|import('vue').Ref} source getter or ref producing a number
 * @param {{ duration?: number, delay?: number }} [options]
 */
export function useCountUp(source, options = {}) {
  const { duration = 700, delay = 0 } = options

  const read = () => {
    const raw = typeof source === 'function' ? source() : source?.value
    const num = Number(raw)
    return Number.isFinite(num) ? num : 0
  }

  const display = ref(0)
  let raf = null

  const easeOutCubic = (t) => 1 - (1 - t) ** 3

  function animateTo(target) {
    if (raf) cancelAnimationFrame(raf)
    const from = Number(display.value) || 0
    if (from === target) {
      display.value = target
      return
    }
    const start = performance.now() + delay
    const delta = target - from
    const step = (now) => {
      const elapsed = now - start
      if (elapsed < 0) {
        raf = requestAnimationFrame(step)
        return
      }
      const progress = Math.min(1, elapsed / duration)
      display.value = from + delta * easeOutCubic(progress)
      if (progress < 1) {
        raf = requestAnimationFrame(step)
      } else {
        raf = null
        display.value = target
      }
    }
    raf = requestAnimationFrame(step)
  }

  watch(read, (value) => animateTo(value), { immediate: true })

  onUnmounted(() => {
    if (raf) cancelAnimationFrame(raf)
  })

  return display
}
