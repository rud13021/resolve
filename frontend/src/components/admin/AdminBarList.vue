<script setup>
import { computed } from 'vue'

/**
 * 가로 막대 목록 (차트 라이브러리 없음). 항목마다 이름 · 막대 · 값을 한 줄로 보여 준다.
 *   items: [{ key, label, sub?, value, display? }]  display 가 있으면 값 대신 그 글자를 쓴다.
 *   max: 막대 100% 기준 (없으면 가장 큰 값)
 * 값은 막대 옆에 글자로도 적어 색에만 기대지 않는다.
 */
const props = defineProps({
  items: { type: Array, default: () => [] },
  max: { type: Number, default: null },
  unit: { type: String, default: '' },
  label: { type: String, required: true },
})

const scaleMax = computed(() => props.max ?? Math.max(1, ...props.items.map((item) => item.value)))
const width = (value) => `${Math.max(0, Math.min(100, (value / scaleMax.value) * 100))}%`
const format = (item) => item.display ?? `${item.value.toLocaleString()}${props.unit}`
</script>

<template>
  <ul class="bar-list" :aria-label="label">
    <li v-for="item in items" :key="item.key" class="bar-row">
      <div class="bar-label">
        <span class="bar-name">{{ item.label }}</span>
        <span v-if="item.sub" class="bar-sub">{{ item.sub }}</span>
      </div>
      <div class="bar-track" aria-hidden="true">
        <span class="bar-fill" :style="{ width: width(item.value) }" />
      </div>
      <strong class="bar-value">{{ format(item) }}</strong>
    </li>
  </ul>
</template>

<style scoped>
.bar-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.bar-row {
  display: grid;
  grid-template-columns: minmax(120px, 200px) minmax(0, 1fr) 64px;
  align-items: center;
  gap: 12px;
}

.bar-label {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.bar-name {
  overflow: hidden;
  font-size: 14px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bar-sub {
  color: var(--color-text-muted);
  font-size: 12px;
}

.bar-track {
  height: 12px;
  border-radius: 4px;
  background: var(--color-surface-subtle);
  overflow: hidden;
}

.bar-fill {
  display: block;
  height: 100%;
  border-radius: 0 4px 4px 0;
  background: var(--color-primary);
}

.bar-value {
  font-size: 14px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}
</style>
