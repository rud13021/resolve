import { defineStore } from 'pinia'
import { ref } from 'vue'

/**
 * 공통 토스트. 화면 어디서나 짧은 알림을 띄운다. (App.vue 에 AppToast 를 한 번 마운트)
 * - type: 'info'(기본) · 'success' · 'error' · 'celebrate'(완주처럼 강조할 알림)
 * - duration: 자동으로 닫히기까지 ms (0 이면 직접 닫을 때까지 유지)
 * 한 번에 너무 많이 쌓이지 않도록 최근 MAX_TOASTS 개만 남긴다.
 */
const MAX_TOASTS = 4
const DEFAULT_DURATION = 3500

export const useToastStore = defineStore('toast', () => {
  const toasts = ref([])
  let nextId = 1
  const timers = new Map()

  function dismiss(id) {
    toasts.value = toasts.value.filter((t) => t.id !== id)
    clearTimeout(timers.get(id))
    timers.delete(id)
  }

  function show(message, { type = 'info', duration = DEFAULT_DURATION } = {}) {
    if (!message) return null
    const id = nextId++
    toasts.value = [...toasts.value, { id, message, type }]
    while (toasts.value.length > MAX_TOASTS) dismiss(toasts.value[0].id)
    if (duration > 0) timers.set(id, setTimeout(() => dismiss(id), duration))
    return id
  }

  const success = (message, options) => show(message, { ...options, type: 'success' })
  const error = (message, options) => show(message, { ...options, type: 'error' })

  return { toasts, show, success, error, dismiss }
})
