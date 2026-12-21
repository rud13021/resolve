<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

/**
 * 검색어 + 셀렉트 필터. 값은 URL 쿼리에 둔다 (새로고침 · 뒤로 가기 유지).
 *   selects: [{ key, label, options: [{ value, label }] }]  ('' = 전체)
 * 조건을 바꾸면 page 쿼리를 지운다. 쿼리를 읽어 서버에 보내는 것은 각 화면이 한다.
 */
const props = defineProps({
  selects: { type: Array, default: () => [] },
  keywordKey: { type: String, default: 'keyword' },
  placeholder: { type: String, default: '검색' },
  showKeyword: { type: Boolean, default: true },
})

const route = useRoute()
const router = useRouter()
const keywordInput = ref('')

watch(
  () => route.query[props.keywordKey],
  (value) => {
    keywordInput.value = typeof value === 'string' ? value : ''
  },
  { immediate: true },
)

function update(changes) {
  const next = { ...route.query, ...changes, page: undefined }
  Object.keys(next).forEach((key) => {
    if (next[key] === undefined || next[key] === null || next[key] === '') delete next[key]
  })
  router.push({ query: next })
}

const selectValue = (key) => (typeof route.query[key] === 'string' ? route.query[key] : '')

function search() {
  update({ [props.keywordKey]: keywordInput.value.trim() || undefined })
}

function reset() {
  const keys = [props.keywordKey, ...props.selects.map((s) => s.key)]
  update(Object.fromEntries(keys.map((key) => [key, undefined])))
}

const hasFilter = () =>
  [props.keywordKey, ...props.selects.map((s) => s.key)].some((key) => route.query[key])
</script>

<template>
  <div class="filter-bar">
    <select
      v-for="select in selects"
      :key="select.key"
      class="input filter-select"
      :value="selectValue(select.key)"
      :aria-label="select.label"
      @change="update({ [select.key]: $event.target.value || undefined })"
    >
      <option value="">{{ select.label }} 전체</option>
      <option v-for="option in select.options" :key="option.value" :value="option.value">
        {{ option.label }}
      </option>
    </select>
    <form v-if="showKeyword" class="search" role="search" @submit.prevent="search">
      <input
        v-model="keywordInput"
        class="input"
        type="search"
        :placeholder="placeholder"
        :aria-label="placeholder"
      />
      <button type="submit" class="btn btn-secondary">검색</button>
    </form>
    <button v-if="hasFilter()" type="button" class="btn-link reset" @click="reset">
      조건 초기화
    </button>
    <div class="filter-extra"><slot /></div>
  </div>
</template>

<style scoped>
.filter-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-select {
  width: auto;
  min-height: 40px;
}

.search {
  display: flex;
  gap: 6px;
}

.search .input {
  width: 260px;
  min-height: 40px;
}

.search .btn {
  min-height: 40px;
}

.reset {
  font-size: 13.5px;
}

.filter-extra {
  display: flex;
  gap: 8px;
  margin-left: auto;
}
</style>
