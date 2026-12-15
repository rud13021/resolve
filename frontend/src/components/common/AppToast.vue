<script setup>
import { storeToRefs } from 'pinia'
import { useToastStore } from '@/stores/toast'

// 공통 토스트 표시 영역. App.vue 에 한 번만 둔다. (모바일에서는 하단 탭 위에 뜬다)
const toastStore = useToastStore()
const { toasts } = storeToRefs(toastStore)

const ICONS = { success: '✓', error: '!', celebrate: '🎉', info: 'i' }
</script>

<template>
  <div class="toast-region" role="status" aria-live="polite">
    <TransitionGroup name="toast">
      <div v-for="toast in toasts" :key="toast.id" class="toast" :class="`toast-${toast.type}`">
        <span class="toast-icon" aria-hidden="true">{{ ICONS[toast.type] || ICONS.info }}</span>
        <p class="toast-message">{{ toast.message }}</p>
        <button
          type="button"
          class="toast-close"
          aria-label="알림 닫기"
          @click="toastStore.dismiss(toast.id)"
        >
          ×
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast-region {
  position: fixed;
  left: 50%;
  bottom: 24px;
  z-index: 200;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  width: min(440px, calc(100vw - 32px));
  transform: translateX(-50%);
  pointer-events: none;
}

.toast {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  width: 100%;
  padding: 12px 12px 12px 14px;
  color: #fff;
  background: #1f2937;
  border-radius: var(--radius);
  box-shadow: var(--shadow-md);
  pointer-events: auto;
}

.toast-success {
  background: #065f46;
}

.toast-error {
  background: #991b1b;
}

.toast-celebrate {
  background: linear-gradient(120deg, var(--color-primary), var(--color-ai));
  box-shadow: var(--shadow-primary);
}

.toast-icon {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  font-size: 13px;
  font-weight: 700;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.18);
}

.toast-celebrate .toast-icon {
  background: none;
  font-size: 18px;
}

.toast-message {
  flex: 1;
  margin: 1px 0 0;
  font-size: 14px;
  line-height: 1.45;
  word-break: keep-all;
}

.toast-close {
  flex: none;
  width: 24px;
  height: 24px;
  padding: 0;
  font-size: 18px;
  line-height: 1;
  color: rgba(255, 255, 255, 0.75);
  background: none;
  border: none;
  cursor: pointer;
}

.toast-close:hover {
  color: #fff;
}

.toast-enter-active,
.toast-leave-active {
  transition:
    opacity 0.2s ease,
    transform 0.2s ease;
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(8px);
}

@media (max-width: 900px) {
  .toast-region {
    bottom: calc(var(--mobile-nav-height) + env(safe-area-inset-bottom, 0px) + 12px);
  }
}
</style>
