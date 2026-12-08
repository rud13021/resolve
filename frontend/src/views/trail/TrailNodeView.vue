<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getTrailNodeDetail } from '@/api/trail'
import MathContent from '@/components/common/MathContent.vue'
import { getErrorMessage } from '@/utils/error'

const route = useRoute()

const conceptId = computed(() => Number(route.params.conceptId))
const school = computed(() => (route.query.school ? String(route.query.school) : ''))

const nodeDetail = ref(null)
const diffFilter = ref('ALL')
const loading = ref(false)
const errorMessage = ref('')

const filteredProblems = computed(() => {
  const list = nodeDetail.value?.problems ?? []
  if (diffFilter.value === 'ALL') return list
  return list.filter((p) => p.difficulty === diffFilter.value)
})

function formatDesc(desc) {
  return (desc || '등록된 개념 설명이 없습니다.').replaceAll('\\n', '\n')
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
  return plain.length > 110 ? `${plain.slice(0, 110)}…` : plain
}

async function fetchNode() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getTrailNodeDetail(conceptId.value, school.value || undefined)
    nodeDetail.value = data
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '개념 상세 정보를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch([conceptId, school], fetchNode, { immediate: true })
</script>

<template>
  <section class="node-page">
    <div class="top-nav">
      <RouterLink :to="{ name: 'trails' }" class="back-link">← 개념 트레일 목록으로</RouterLink>
    </div>

    <p v-if="loading" class="state-box">개념 정보를 불러오는 중…</p>
    <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <template v-else-if="nodeDetail">
      <article class="card concept-card">
        <div class="concept-head">
          <div>
            <span class="semester-tag">{{ nodeDetail.concept.semester }}</span>
            <h1 class="page-title">
              <MathContent :content="nodeDetail.concept.name" inline />
            </h1>
            <p v-if="nodeDetail.concept.chapter" class="chapter">{{ nodeDetail.concept.chapter }}</p>
          </div>
          <div class="completion-box">
            <span class="comp-label">정복률</span>
            <strong class="comp-val">{{ nodeDetail.completionRate }}%</strong>
            <span class="comp-sub">
              {{ nodeDetail.masteredProblemCount }} / {{ nodeDetail.totalProblemCount }}문항 정답
            </span>
          </div>
        </div>

        <div class="desc-box">
          <MathContent :content="formatDesc(nodeDetail.concept.description)" />
        </div>

        <div class="edge-grid">
          <div class="edge-col">
            <h3 class="sub-title">선수 개념 (이전에 알아야 할 기초)</h3>
            <p v-if="!nodeDetail.directPrerequisites?.length" class="empty-sm">등록된 선수 개념이 없습니다.</p>
            <div v-else class="chip-wrap">
              <RouterLink v-for="c in nodeDetail.directPrerequisites" :key="c.conceptId"
                :to="{ name: 'trail-node', params: { conceptId: c.conceptId } }" class="concept-chip chip-prev">
                ←
                <MathContent :content="c.name" inline /> ({{ c.semester }})
              </RouterLink>
            </div>
          </div>

          <div class="edge-col">
            <h3 class="sub-title">후속 개념 (이어서 배울 확장 개념)</h3>
            <p v-if="!nodeDetail.directNextConcepts?.length" class="empty-sm">등록된 후속 개념이 없습니다.</p>
            <div v-else class="chip-wrap">
              <RouterLink v-for="c in nodeDetail.directNextConcepts" :key="c.conceptId"
                :to="{ name: 'trail-node', params: { conceptId: c.conceptId } }" class="concept-chip chip-next">
                <MathContent :content="c.name" inline /> ({{ c.semester }}) →
              </RouterLink>
            </div>
          </div>
        </div>
      </article>

      <section class="card problems-card">
        <div class="problems-head">
          <h2 class="section-title">단계별 연습 문제 ({{ nodeDetail.totalProblemCount }}문항)</h2>
          <div class="diff-tabs">
            <button v-for="d in ['ALL', '하', '중', '상']" :key="d" type="button" class="diff-tab"
              :class="{ active: diffFilter === d }" @click="diffFilter = d">
              {{ d === 'ALL' ? '전체' : `난이도 ${d}` }}
            </button>
          </div>
        </div>

        <p v-if="filteredProblems.length === 0" class="empty-sm">해당 난이도의 연습 문제가 없습니다.</p>

        <ul v-else class="problem-list">
          <li v-for="p in filteredProblems" :key="p.problemId" class="problem-row">
            <div class="row-status">
              <span v-if="p.everCorrect" class="status-dot dot-ok" title="정답 완료">✓</span>
              <span v-else-if="p.solved" class="status-dot dot-wrong" title="오답 이력">!</span>
              <span v-else class="status-dot dot-none" title="미도전">·</span>
            </div>

            <div class="row-main">
              <div class="row-tags">
                <span class="tag">{{ p.difficulty }}</span>
                <span class="tag tag-sub">{{ p.school }} {{ p.grade }}</span>
                <span class="tag tag-sub">#{{ p.problemId }}</span>
                <span v-if="p.attemptCount > 0" class="attempt-text">{{ p.attemptCount }}회 도전</span>
              </div>
              <MathContent :content="previewText(p.questionText)" class="row-preview" />
            </div>

            <RouterLink :to="{ name: 'problem-solve', params: { problemId: p.problemId } }"
              class="btn btn-primary btn-sm">
              {{ p.everCorrect ? '복습' : '풀기' }}
            </RouterLink>
          </li>
        </ul>
      </section>
    </template>
  </section>
</template>

<style scoped>
.node-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.back-link {
  color: var(--color-text-sub);
  font-size: 14px;
  font-weight: 600;
  text-decoration: none;
}

.back-link:hover {
  color: var(--color-primary);
}

.state-box {
  padding: 48px;
  text-align: center;
  color: var(--color-text-sub);
}

.card {
  padding: 22px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.concept-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.semester-tag {
  display: inline-block;
  margin-bottom: 6px;
  padding: 2px 10px;
  border-radius: 999px;
  background: #e7f5ff;
  color: #1971c2;
  font-size: 12px;
  font-weight: 700;
}

.page-title {
  margin: 0;
  font-size: 24px;
}

.chapter {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.completion-box {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  padding: 10px 14px;
  border-radius: var(--radius);
  background: var(--color-bg);
}

.comp-label {
  font-size: 11px;
  color: var(--color-text-sub);
}

.comp-val {
  font-size: 22px;
  color: var(--color-primary);
}

.comp-sub {
  font-size: 12px;
  color: var(--color-text-sub);
}

.desc-box {
  padding: 16px;
  border-radius: var(--radius);
  background: var(--color-bg);
  margin-bottom: 18px;
  font-size: 14px;
}

.edge-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--color-border);
}

.sub-title {
  margin: 0 0 10px;
  font-size: 14px;
}

.empty-sm {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.chip-wrap {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.concept-chip {
  padding: 6px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  text-decoration: none;
}

.chip-prev {
  background: #fff4e6;
  color: #d9480f;
}

.chip-next {
  background: #edf2ff;
  color: #364fc7;
}

.problems-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.section-title {
  margin: 0;
  font-size: 18px;
}

.diff-tabs {
  display: flex;
  gap: 6px;
}

.diff-tab {
  padding: 5px 12px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}

.diff-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
  font-weight: 700;
}

.problem-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.problem-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
}

.status-dot {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  font-size: 13px;
  font-weight: 800;
}

.dot-ok {
  background: #ebfbee;
  color: #2b8a3e;
}

.dot-wrong {
  background: #fff5f5;
  color: #c92a2a;
}

.dot-none {
  background: var(--color-bg);
  color: var(--color-text-sub);
}

.row-main {
  flex: 1;
  min-width: 0;
}

.row-tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-bottom: 4px;
}

.tag {
  padding: 2px 8px;
  border-radius: 999px;
  background: #fff4e6;
  color: #d9480f;
  font-size: 11px;
  font-weight: 700;
}

.tag-sub {
  background: #f1f3f5;
  color: #495057;
}

.attempt-text {
  font-size: 12px;
  color: var(--color-text-sub);
}

.row-preview {
  font-size: 14px;
}

.btn-sm {
  height: 34px;
  padding: 0 14px;
  font-size: 13px;
  white-space: nowrap;
}

@media (max-width: 768px) {
  .edge-grid {
    grid-template-columns: 1fr;
  }
}
</style>
