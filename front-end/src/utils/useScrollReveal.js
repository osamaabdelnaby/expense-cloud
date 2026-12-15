/**
 * Scroll-reveal directive: fades/slides an element into view the first time it
 * crosses the viewport (threshold 0.1). Pair with the shared `.reveal` /
 * `.reveal-in` classes in styles.css. Optional stagger: v-reveal="{ delay: 120 }".
 */
export const vReveal = {
  mounted(el, binding) {
    el.classList.add('reveal')

    const delay = binding.value?.delay
    if (delay) el.style.setProperty('--reveal-delay', `${delay}ms`)

    if (typeof IntersectionObserver === 'undefined') {
      el.classList.add('reveal-in')
      return
    }

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            el.classList.add('reveal-in')
            observer.unobserve(el)
          }
        })
      },
      { threshold: 0.1 }
    )
    observer.observe(el)
    el._revealObserver = observer
  },
  unmounted(el) {
    el._revealObserver?.disconnect()
    delete el._revealObserver
  }
}
