<script setup>
import { onMounted, reactive, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { deleteWrongNote, getWrongNotes } from '@/api/wrongNote'
import AppPagination from '@/components/common/AppPagination.vue'
import MathContent from '@/components/common/MathContent.vue'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'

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
    fetchList(page.value)
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '오답노트 제외에 실패했어요.')
  }
}

function previewText(raw) {
  if (!raw) return ''
  const plain = raw
    .replace(/<style[\s\S]*?<\/style>/gi, ' ')
    .replace(/```html[\s\S]*?```/gi, ' [표 포함] ')
    .replace(/<table[\s\S]*?<\/table>/gi, ' [표 포함] ')
    .replace(/<[^>]+>/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
  return plain.length > 120 ? `${plain.slice(0, 120)}…` : plain
}

onMounted(() => fetchList(0))
</script>

<template>
  <section class="wrong-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">오답 클리닉</h1>
        <p class="page-sub">
          틀린 문제의 선수 개념 구멍을 찾고, 쌍둥이 문제를 해결해 완벽히 극복 인증을 받아보세요.
        </p>
      </div>
      <RouterLink :to="{ name: 'dashboard' }" class="btn btn-secondary">학습 대시보드</RouterLink>
    </div>

    <div class="filter-bar">
      <div class="status-tabs">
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

      <select v-model="filters.wrongReason" class="input reason-select" @change="fetchList(0)">
        <option v-for="r in REASONS" :key="r || 'all'" :value="r">
          {{ r || '전체 오답 원인' }}
        </option>
      </select>
    </div>

    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>
    <p v-else-if="loading" class="state-box">오답노트를 불러오는 중…</p>
    <div v-else-if="items.length === 0" class="state-box">
      <p>조건에 해당하는 오답 항목이 없습니다.</p>
      <RouterLink :to="{ name: 'problems' }" class="btn btn-primary">문제 풀러 가기</RouterLink>
    </div>

    <template v-else>
      <p class="count-text">총 <strong>{{ totalElements }}</strong>건</p>
      <ul class="wrong-list">
        <li v-for="item in items" :key="item.detailId" class="wrong-card">
          <div class="card-top">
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
            <span class="date">{{ formatDateTime(item.solvedAt) }}</span>
          </div>

          <MathContent :content="previewText(item.questionText)" class="preview" />

          <div class="answer-line">
            <span>내 답안: <strong>
                <MathContent :content="item.submittedAnswer" inline />
              </strong></span>
            <span>정답: <strong>
                <MathContent :content="item.correctAnswer" inline />
              </strong></span>
            <span v-if="item.wrongMemo" class="memo-text">메모: {{ item.wrongMemo }}</span>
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
                클리닉 처방전 열기 →
              </RouterLink>
            </div>
          </div>
        </li>
      </ul>

      <AppPagination :page="page" :total-pages="totalPages" @change="fetchList" />
    </template>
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

.page-title {
  margin: 0 0 6px;
  font-size: 26px;
}

.page-sub {
  margin: 0;
  font-size: 14px;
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
}

.tab-btn {
  padding: 7px 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.tab-btn.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.reason-select {
  width: 170px;
}

.count-text {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.state-box {
  padding: 48px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  text-align: center;
  color: var(--color-text-sub);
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
  padding: 18px 20px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.pill {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.pill-ok {
  background: #ebfbee;
  color: #2b8a3e;
}

.pill-warn {
  background: #fff5f5;
  color: #c92a2a;
}

.pill-cat {
  background: #e7f5ff;
  color: #1971c2;
}

.pill-concept {
  background: #f3f0ff;
  color: #6741d9;
}

.pill-reason {
  background: #fff4e6;
  color: #d9480f;
}

.pill-vision {
  background: #edf2ff;
  color: #364fc7;
}

.date {
  font-size: 12px;
  color: var(--color-text-sub);
}

.preview {
  font-size: 14px;
}

.answer-line {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  padding: 10px 12px;
  border-radius: var(--radius);
  background: var(--color-bg);
  font-size: 13px;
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
}

.link-danger {
  border: none;
  background: none;
  padding: 0;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}

.link-danger:hover {
  color: var(--color-danger);
}

.foot-actions {
  display: flex;
  gap: 8px;
}

.btn-sm {
  height: 34px;
  padding: 0 12px;
  font-size: 13px;
}
</style>
