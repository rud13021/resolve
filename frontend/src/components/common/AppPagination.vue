<script setup>
import { computed } from 'vue'

/** 페이지 번호 (0부터 시작하는 서버 page 를 그대로 사용, 화면에는 1부터 표시) */
const props = defineProps({
  page: { type: Number, required: true },
  totalPages: { type: Number, required: true },
  windowSize: { type: Number, default: 5 },
})
const emit = defineEmits(['change'])

const pages = computed(() => {
  const half = Math.floor(props.windowSize / 2)
  let start = Math.max(0, props.page - half)
  const end = Math.min(props.totalPages - 1, start + props.windowSize - 1)
  start = Math.max(0, end - props.windowSize + 1)
  return Array.from({ length: end - start + 1 }, (_, i) => start + i)
})

function go(target) {
  if (target >= 0 && target < props.totalPages && target !== props.page) {
    emit('change', target)
  }
}
</script>

<template>
  <nav v-if="totalPages > 1" class="pagination" aria-label="페이지">
    <button type="button" class="page-btn" :disabled="page === 0" @click="go(page - 1)">
      이전
    </button>
    <button
      v-for="p in pages"
      :key="p"
      type="button"
      class="page-btn"
      :class="{ active: p === page }"
      :aria-current="p === page ? 'page' : undefined"
      @click="go(p)"
    >
      {{ p + 1 }}
    </button>
    <button type="button" class="page-btn" :disabled="page >= totalPages - 1" @click="go(page + 1)">
      다음
    </button>
  </nav>
</template>

<style scoped>
.pagination {
  display: flex;
  justify-content: center;
  gap: 4px;
  margin-top: 20px;
}

.page-btn {
  min-width: 36px;
  height: 36px;
  padding: 0 10px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  font-size: 14px;
  cursor: pointer;
}

.page-btn:disabled {
  color: var(--color-text-sub);
  cursor: not-allowed;
  opacity: 0.6;
}

.page-btn.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
  font-weight: 700;
}
</style>
