<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { deleteWrongNote, getWrongNotes } from '@/api/wrongNote'
import AppPagination from '@/components/common/AppPagination.vue'
import MathContent from '@/components/common/MathContent.vue'
import WrongNoteExamModal from '@/components/wrongnote/WrongNoteExamModal.vue'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'
import { formatMathPreview } from '@/utils/mathPreview'
import { useToastStore } from '@/stores/toast'

const toast = useToastStore()

const REASONS = ['', '개념부족', '계산실수', '문제오독', '시간부족']

const filters = reactive({
  resolved: 'false', // '' | 'false' | 'true'
  wrongReason: '',
})

const items = ref([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const loading = ref(false)
const errorMessage = ref('')

// 시험지 출제용 선택 상태 (detailId -> wrongNote item, 페이지 이동해도 유지)
const selectedMap = ref(new Map())
const examModalOpen = ref(false)
const examTargetItems = ref([])

const selectedCount = computed(() => selectedMap.value.size)

const isCurrentPageAllSelected = computed(
  () =>
    items.value.length > 0 &&
    items.value.every((item) => selectedMap.value.has(item.detailId)),
)

function isSelected(detailId) {
  return selectedMap.value.has(detailId)
}

function toggleSelect(item) {
  const next = new Map(selectedMap.value)
  if (next.has(item.detailId)) {
    next.delete(item.detailId)
  } else {
    next.set(item.detailId, item)
  }
  selectedMap.value = next
}

function toggleSelectCurrentPage() {
  const next = new Map(selectedMap.value)
  if (isCurrentPageAllSelected.value) {
    items.value.forEach((item) => next.delete(item.detailId))
  } else {
    items.value.forEach((item) => next.set(item.detailId, item))
  }
  selectedMap.value = next
}

function clearSelection() {
  selectedMap.value = new Map()
}

function openExamModal() {
  if (selectedCount.value > 0) {
    examTargetItems.value = Array.from(selectedMap.value.values())
  } else if (items.value.length > 0) {
    // 선택 없이 버튼 클릭 시 현재 목록(최대 10문항)으로 즉시 시험지 생성
    examTargetItems.value = items.value.slice(0, 10)
  } else {
    return
  }
  examModalOpen.value = true
}

async function fetchList(targetPage = 0) {
  loading.value = true
  errorMessage.value = ''
  page.value = targetPage
  try {
    const params = { page: targetPage, size: 10 }
    if (filters.resolved !== '') params.resolved = filters.resolved === 'true'
    if (filters.wrongReason) params.wrongReason = filters.wrongReason

    const { data } = await getWrongNotes(params)
    if (Array.isArray(data)) {
      items.value = data
      totalPages.value = 1
      totalElements.value = data.length
    } else {
      items.value = data?.content ?? []
      totalPages.value = data?.totalPages ?? 0
      totalElements.value = data?.totalElements ?? items.value.length
    }
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '오답노트 목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

async function handleRemove(detailId) {
  if (!window.confirm('이 항목을 오답노트에서 제외할까요?')) return
  try {
    await deleteWrongNote(detailId)
  } catch (error) {
    toast.error(getErrorMessage(error, '오답노트 제외에 실패했어요.'))
    return
  }
  if (selectedMap.value.has(detailId)) {
    const next = new Map(selectedMap.value)
    next.delete(detailId)
    selectedMap.value = next
  }
  fetchList(page.value)
}

function previewText(raw) {
  return formatMathPreview(raw, 120)
}

onMounted(() => fetchList(0))
</script>

<template>
  <section class="wrong-page">
    <div class="page-head">
      <div>
        <span class="page-kicker">WRONG-NOTE CLINIC</span>
        <h1 class="page-title">오답 클리닉</h1>
        <p class="page-sub">
          틀린 문제의 선수 개념 구멍을 찾고, 쌍둥이 문제를 해결해 완벽히 극복 인증을 받아보세요.
        </p>
      </div>
      <div class="head-actions">
        <button type="button" class="btn btn-primary head-btn"
          :disabled="loading || (selectedCount === 0 && items.length === 0)" @click="openExamModal">
          {{
            selectedCount > 0
              ? `오답 시험지 만들기 (${selectedCount}문항)`
              : '오답 시험지 만들기 / PDF'
          }}
        </button>
        <RouterLink :to="{ name: 'dashboard' }" class="btn btn-secondary head-btn">
          학습 대시보드
        </RouterLink>
      </div>
    </div>

    <div class="filter-bar">
      <div class="status-tabs" role="tablist" aria-label="극복 상태 필터">
        <button v-for="tab in [
          { val: 'false', label: '미극복 오답' },
          { val: 'true', label: '극복 완료' },
          { val: '', label: '전체 보기' },
        ]" :key="tab.val" type="button" class="tab-btn" :class="{ active: filters.resolved === tab.val }" @click="
            filters.resolved = tab.val;
          fetchList(0)
            ">
          {{ tab.label }}
        </button>
      </div>

      <select v-model="filters.wrongReason" class="input reason-select" aria-label="오답 원인 필터" @change="fetchList(0)">
        <option v-for="r in REASONS" :key="r || 'all'" :value="r">
          {{ r || '전체 오답 원인' }}
        </option>
      </select>
    </div>

    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <div v-else-if="loading" class="wrong-list">
      <div v-for="n in 3" :key="n" class="card">
        <div class="skeleton" style="height: 20px; width: 55%; margin-bottom: 12px"></div>
        <div class="skeleton" style="height: 44px; width: 100%; margin-bottom: 12px"></div>
        <div class="skeleton" style="height: 34px; width: 70%"></div>
      </div>
    </div>

    <div v-else-if="items.length === 0" class="state-box">
      <p class="empty-title">조건에 해당하는 오답 항목이 없습니다.</p>
      <RouterLink :to="{ name: 'problems' }" class="btn btn-primary">문제 풀러 가기 →</RouterLink>
    </div>

    <template v-else>
      <div class="list-toolbar">
        <p class="count-text">총 <strong>{{ totalElements }}</strong>건</p>
        <div class="select-controls">
          <button type="button" class="mini-btn" @click="toggleSelectCurrentPage">
            {{ isCurrentPageAllSelected ? '현재 페이지 선택 해제' : '현재 페이지 전체 선택' }}
          </button>
          <button v-if="selectedCount > 0" type="button" class="mini-btn" @click="clearSelection">
            선택 초기화 ({{ selectedCount }})
          </button>
        </div>
      </div>

      <ul class="wrong-list">
        <li v-for="item in items" :key="item.detailId" class="wrong-card" :class="{
          'is-resolved': item.resolved,
          'is-selected': isSelected(item.detailId),
        }">
          <div class="card-top">
            <div class="top-left">
              <label class="select-check" :title="'시험지에 담기'">
                <input type="checkbox" :checked="isSelected(item.detailId)" @change="toggleSelect(item)" />
                <span class="sr-only">시험지에 이 문항 담기</span>
              </label>

              <div class="tags">
                <span class="pill" :class="item.resolved ? 'pill-ok' : 'pill-warn'">
                  {{ item.resolved ? '극복 완료' : '미극복' }}
                </span>
                <span class="pill pill-cat">{{ item.category }}</span>
                <span class="pill pill-concept">
                  <MathContent :content="item.conceptName" inline />
                </span>
                <span v-if="item.wrongReason" class="pill pill-reason">{{ item.wrongReason }}</span>
                <span v-if="item.latestPartialScore != null" class="pill pill-vision">
                  Vision {{ item.latestPartialScore }}점
                </span>
              </div>
            </div>
            <span class="date">{{ formatDateTime(item.solvedAt) }}</span>
          </div>

          <MathContent :content="previewText(item.questionText)" class="preview" />

          <div class="answer-line">
            <span class="ans-chip">
              내 답안
              <strong class="wrong-val">
                <MathContent :content="item.submittedAnswer" inline />
              </strong>
            </span>
            <span class="ans-chip">
              정답
              <strong class="right-val">
                <MathContent :content="item.correctAnswer" inline />
              </strong>
            </span>
            <span v-if="item.wrongMemo" class="memo-text">메모 · {{ item.wrongMemo }}</span>
          </div>

          <div class="card-foot">
            <button type="button" class="link-danger" @click="handleRemove(item.detailId)">
              오답노트 제외
            </button>
            <div class="foot-actions">
              <RouterLink :to="{ name: 'problem-solve', params: { problemId: item.problemId } }"
                class="btn btn-secondary btn-sm">
                원문제 다시 풀기
              </RouterLink>
              <RouterLink :to="{ name: 'wrong-note-detail', params: { detailId: item.detailId } }"
                class="btn btn-primary btn-sm">
                클리닉 처방전 →
              </RouterLink>
            </div>
          </div>
        </li>
      </ul>

      <AppPagination :page="page" :total-pages="totalPages" @change="fetchList" />
    </template>

    <WrongNoteExamModal :open="examModalOpen" :items="examTargetItems" @close="examModalOpen = false" />
  </section>
</template>

<style scoped>
.wrong-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 14px;
  flex-wrap: wrap;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.page-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-primary);
  margin-bottom: 4px;
}

.page-sub {
  margin: 0;
  font-size: 14.5px;
  color: var(--color-text-sub);
}

.filter-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.status-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.tab-btn {
  min-height: 40px;
  padding: 7px 15px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    border-color 0.15s ease,
    color 0.15s ease;
}

.tab-btn:hover {
  border-color: var(--color-primary-border);
  color: var(--color-text);
}

.tab-btn.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
}

.reason-select {
  width: 180px;
}

.list-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.select-controls {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.mini-btn {
  padding: 6px 12px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}

.mini-btn:hover {
  border-color: var(--color-primary-border);
  color: var(--color-primary);
}

.count-text {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.count-text strong {
  color: var(--color-text);
  font-variant-numeric: tabular-nums;
}

.empty-title {
  margin: 0 0 14px;
  font-size: 15px;
}

.wrong-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.wrong-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 20px 22px;
  border: 1px solid var(--color-border);
  border-radius: 16px;
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
  transition:
    border-color 0.16s ease,
    box-shadow 0.16s ease,
    background-color 0.16s ease;
}

.wrong-card:hover {
  border-color: var(--color-primary-border);
  box-shadow: var(--shadow-sm);
}

.wrong-card.is-resolved {
  border-color: #a7f3d0;
  background: linear-gradient(180deg, #f6fef9 0%, #ffffff 100%);
}

.wrong-card.is-selected {
  border-color: var(--color-primary);
  box-shadow: 0 0 0 2px rgba(79, 70, 229, 0.14);
}

.card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.top-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.select-check {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.select-check input {
  width: 18px;
  height: 18px;
  accent-color: var(--color-primary);
  cursor: pointer;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.pill {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 700;
}

.pill-ok {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.pill-warn {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.pill-cat {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.pill-concept {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.pill-reason {
  background: var(--color-warn-bg);
  color: var(--color-warn);
}

.pill-vision {
  background: #ede9fe;
  color: var(--color-ai);
}

.date {
  font-size: 12px;
  color: var(--color-text-muted);
}

.preview {
  font-size: 14.5px;
  line-height: 1.65;
  overflow-x: auto;
}

.answer-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  padding: 11px 14px;
  border-radius: 12px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
  font-size: 13.5px;
}

.ans-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text-sub);
}

.wrong-val {
  color: var(--color-danger);
}

.right-val {
  color: var(--color-success);
}

.memo-text {
  color: var(--color-text-sub);
}

.card-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding-top: 6px;
}

.link-danger {
  border: none;
  background: none;
  padding: 4px 0;
  color: var(--color-text-muted);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.link-danger:hover {
  color: var(--color-danger);
  text-decoration: underline;
}

.foot-actions {
  display: flex;
  gap: 8px;
}

.btn-sm {
  min-height: 38px;
  padding: 0 14px;
  font-size: 13.5px;
}

@media (max-width: 640px) {
  .head-actions {
    width: 100%;
    flex-direction: column;
  }

  .head-btn,
  .reason-select {
    width: 100%;
  }

  .status-tabs {
    width: 100%;
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .tab-btn {
    padding: 7px 6px;
    font-size: 13px;
  }

  .wrong-card {
    padding: 16px;
  }

  .card-foot {
    flex-direction: column-reverse;
    align-items: stretch;
  }

  .foot-actions {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }

  .link-danger {
    text-align: center;
  }
}
</style>
