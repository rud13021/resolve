<script setup>
/**
 * 관리자 목록 테이블.
 *   columns: [{ key, label, width?, align?: 'left'|'right'|'center', nowrap? }]
 *   셀 내용은 #cell-<key>="{ row }" 슬롯으로 바꿀 수 있다. (없으면 row[key])
 * 행을 누르면(Enter 포함) row-click 을 보낸다. selectedKey 와 같은 행은 강조한다.
 */
defineProps({
  columns: { type: Array, required: true },
  rows: { type: Array, default: () => [] },
  rowKey: { type: String, required: true },
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
  emptyText: { type: String, default: '조건에 맞는 항목이 없어요.' },
  selectedKey: { type: [Number, String], default: null },
  rowClass: { type: Function, default: null },
})
const emit = defineEmits(['row-click', 'retry'])
</script>

<template>
  <div class="admin-table card">
    <div v-if="loading && rows.length === 0" class="table-state">불러오는 중…</div>
    <div v-else-if="error" class="table-state">
      <p>{{ error }}</p>
      <button type="button" class="btn btn-secondary" @click="emit('retry')">다시 시도</button>
    </div>
    <div v-else-if="rows.length === 0" class="table-state">{{ emptyText }}</div>
    <div v-else class="table-wrap" :class="{ dimmed: loading }">
      <table class="table">
        <thead>
          <tr>
            <th
              v-for="column in columns"
              :key="column.key"
              scope="col"
              :style="{ width: column.width, textAlign: column.align ?? 'left' }"
            >
              {{ column.label }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="row in rows"
            :key="row[rowKey]"
            tabindex="0"
            :class="[{ selected: row[rowKey] === selectedKey }, rowClass?.(row)]"
            :aria-selected="row[rowKey] === selectedKey"
            @click="emit('row-click', row)"
            @keydown.enter.self="emit('row-click', row)"
          >
            <td
              v-for="column in columns"
              :key="column.key"
              :class="{ nowrap: column.nowrap }"
              :style="{ textAlign: column.align ?? 'left' }"
            >
              <slot :name="`cell-${column.key}`" :row="row">{{ row[column.key] }}</slot>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<style scoped>
.admin-table {
  padding: 0;
  overflow: hidden;
}

.table-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 48px 20px;
  color: var(--color-text-sub);
  text-align: center;
}

.table-state p {
  margin: 0;
}

.table-wrap {
  overflow-x: auto;
  transition: opacity 0.15s ease;
}

.table-wrap.dimmed {
  opacity: 0.6;
}

.table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.table th,
.table td {
  padding: 11px 14px;
  border-bottom: 1px solid var(--color-border);
  vertical-align: middle;
}

.table th {
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
}

.table tbody tr {
  cursor: pointer;
}

.table tbody tr:hover {
  background: var(--color-surface-subtle);
}

.table tbody tr:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: -2px;
}

.table tbody tr.selected {
  background: var(--color-primary-soft);
}

.table tbody tr:last-child td {
  border-bottom: none;
}

.nowrap {
  white-space: nowrap;
}
</style>
