<script setup>
import { onMounted, ref, watch } from 'vue'

/**
 * 공통 모달. 브라우저의 <dialog> 를 써서 Esc 닫기 · 포커스 가두기 · 배경 비활성화를 맡긴다.
 *   <AppModal v-model:open="open" title="제목">본문<template #footer>버튼</template></AppModal>
 */
defineProps({
  title: { type: String, required: true },
})
const open = defineModel('open', { type: Boolean, default: false })

const dialog = ref(null)

function sync() {
  const element = dialog.value
  if (!element) return
  if (open.value && !element.open) element.showModal()
  else if (!open.value && element.open) element.close()
}

watch(open, sync)
onMounted(sync)

/** 모달 바깥(배경)을 누르면 닫는다. 배경은 dialog 요소 자신으로 클릭이 들어온다. */
function onBackdropClick(event) {
  if (event.target === dialog.value) open.value = false
}
</script>

<template>
  <dialog ref="dialog" class="modal" @close="open = false" @click="onBackdropClick">
    <div class="modal-body">
      <header class="modal-header">
        <h2 class="modal-title">{{ title }}</h2>
        <button type="button" class="close" aria-label="닫기" @click="open = false">✕</button>
      </header>
      <div class="modal-content">
        <slot />
      </div>
      <footer v-if="$slots.footer" class="modal-footer">
        <slot name="footer" />
      </footer>
    </div>
  </dialog>
</template>

<style scoped>
.modal {
  width: min(560px, calc(100vw - 32px));
  max-height: calc(100vh - 64px);
  padding: 0;
  border: none;
  border-radius: 12px;
  color: var(--color-text);
}

.modal::backdrop {
  background: rgb(0 0 0 / 45%);
}

.modal-body {
  display: flex;
  flex-direction: column;
  max-height: calc(100vh - 64px);
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 20px;
  border-bottom: 1px solid var(--color-border);
}

.modal-title {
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

.modal-content {
  padding: 20px;
  overflow-y: auto;
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 14px 20px;
  border-top: 1px solid var(--color-border);
}
</style>
