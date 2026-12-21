<script setup>
import { onBeforeUnmount, watch } from 'vue'

/**
 * 오른쪽에서 나오는 상세 패널. 목록은 그대로 두고 옆에 연다 (배경을 막지 않음).
 *   <AdminDetailDrawer v-model:open="open" title="회원 상세">…<template #footer>…</template></AdminDetailDrawer>
 * Esc 로 닫는다. (확인 모달이 열려 있으면 모달이 먼저 Esc 를 받는다)
 */
defineProps({
  title: { type: String, required: true },
})
const open = defineModel('open', { type: Boolean, default: false })

function onKeydown(event) {
  if (event.key === 'Escape' && !document.querySelector('dialog[open]')) open.value = false
}

watch(
  open,
  (value) => {
    if (value) window.addEventListener('keydown', onKeydown)
    else window.removeEventListener('keydown', onKeydown)
  },
  { immediate: true },
)
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <Transition name="drawer">
    <aside v-if="open" class="drawer" role="complementary" :aria-label="title">
      <header class="drawer-header">
        <h2 class="drawer-title">{{ title }}</h2>
        <button type="button" class="close" aria-label="상세 닫기" @click="open = false">✕</button>
      </header>
      <div class="drawer-body">
        <slot />
      </div>
      <footer v-if="$slots.footer" class="drawer-footer">
        <slot name="footer" />
      </footer>
    </aside>
  </Transition>
</template>

<style scoped>
.drawer {
  position: fixed;
  top: 0;
  right: 0;
  bottom: 0;
  z-index: 40;
  display: flex;
  flex-direction: column;
  width: min(480px, 100vw);
  border-left: 1px solid var(--color-border);
  background: var(--color-surface);
  box-shadow: var(--shadow-md);
}

.drawer-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 20px;
  border-bottom: 1px solid var(--color-border);
}

.drawer-title {
  margin: 0;
  font-size: 17px;
}

.close {
  width: 32px;
  height: 32px;
  border: none;
  border-radius: 6px;
  background: none;
  color: var(--color-text-sub);
  font-size: 15px;
  cursor: pointer;
}

.close:hover {
  background: var(--color-bg);
}

.drawer-body {
  flex: 1;
  padding: 20px;
  overflow-y: auto;
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  flex-wrap: wrap;
  padding: 14px 20px;
  border-top: 1px solid var(--color-border);
}

.drawer-enter-active,
.drawer-leave-active {
  transition: transform 0.2s ease;
}

.drawer-enter-from,
.drawer-leave-to {
  transform: translateX(100%);
}
</style>
