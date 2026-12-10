<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getTrailNodeDetail } from '@/api/trail'
import ConceptVideoPanel from '@/components/common/ConceptVideoPanel.vue'
import MathContent from '@/components/common/MathContent.vue'
import { getErrorMessage } from '@/utils/error'
import { formatMathPreview } from '@/utils/mathPreview'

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

const videoConcept = computed(() => {
  const c = nodeDetail.value?.concept
  if (!c) return null
  return {
    conceptId: c.conceptId ?? conceptId.value,
    name: c.name,
    semester: c.semester,
  }
})

function formatDesc(desc) {
  return (desc || '등록된 개념 설명이 없습니다.').replaceAll('\\n', '\n')
}

function previewText(raw) {
  return formatMathPreview(raw, 110)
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
      <RouterLink :to="{ name: 'trails' }" class="back-link">
        <span aria-hidden="true">←</span>
        개념 트레일 목록으로
      </RouterLink>
    </div>

    <div v-if="loading" class="card">
      <div class="skeleton" style="height: 26px; width: 42%; margin-bottom: 14px"></div>
      <div class="skeleton" style="height: 92px; width: 100%; margin-bottom: 14px"></div>
      <div class="skeleton" style="height: 54px; width: 100%"></div>
    </div>

    <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <template v-else-if="nodeDetail">
      <article class="card concept-card">
        <div class="concept-head">
          <div class="concept-title-wrap">
            <span class="semester-tag">{{ nodeDetail.concept.semester }}</span>
            <h1 class="page-title">
              <MathContent :content="nodeDetail.concept.name" inline />
            </h1>
            <p v-if="nodeDetail.concept.chapter" class="chapter">{{ nodeDetail.concept.chapter }}</p>
          </div>
          <div class="completion-box">
            <span class="comp-label">개념 정복률</span>
            <strong class="comp-val">{{ nodeDetail.completionRate }}%</strong>
            <span class="comp-sub">
              {{ nodeDetail.masteredProblemCount }} / {{ nodeDetail.totalProblemCount }}문항 정답
            </span>
          </div>
        </div>

        <div class="desc-box">
          <MathContent :content="formatDesc(nodeDetail.concept.description)" />
        </div>

        <ConceptVideoPanel :concept="videoConcept" class="trail-video-panel" />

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
          <div class="diff-tabs" role="tablist">
            <button v-for="d in ['ALL', '하', '중', '상']" :key="d" type="button" class="diff-tab"
              :class="{ active: diffFilter === d }" @click="diffFilter = d">
              {{ d === 'ALL' ? '전체' : `난이도 ${d}` }}
            </button>
          </div>
        </div>

        <p v-if="filteredProblems.length === 0" class="empty-sm">해당 난이도의 연습 문제가 없습니다.</p>

        <ul v-else class="problem-list">
          <li v-for="p in filteredProblems" :key="p.problemId" class="problem-row">
            <div class="row-left">
              <span v-if="p.everCorrect" class="status-dot dot-ok" title="정답 완료">✓</span>
              <span v-else-if="p.solved" class="status-dot dot-wrong" title="오답 이력">!</span>
              <span v-else class="status-dot dot-none" title="미도전">·</span>

              <div class="row-main">
                <div class="row-tags">
                  <span class="tag">{{ p.difficulty }}</span>
                  <span class="tag tag-sub">{{ p.school }} {{ p.grade }}</span>
                  <span class="tag tag-sub">#{{ p.problemId }}</span>
                  <span v-if="p.attemptCount > 0" class="attempt-text">{{ p.attemptCount }}회 도전</span>
                </div>
                <MathContent :content="previewText(p.questionText)" class="row-preview" />
              </div>
            </div>

            <RouterLink :to="{ name: 'problem-solve', params: { problemId: p.problemId } }"
              class="btn btn-primary btn-sm solve-btn">
              {{ p.everCorrect ? '복습 →' : '풀기 →' }}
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
  gap: 18px;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 999px;
  color: var(--color-text-sub);
  font-size: 14px;
  font-weight: 600;
}

.back-link:hover {
  background: var(--color-surface);
  color: var(--color-primary);
}

.concept-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.concept-title-wrap {
  flex: 1;
  min-width: 220px;
}

.semester-tag {
  display: inline-block;
  margin-bottom: 6px;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 12px;
  font-weight: 700;
}

.chapter {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--color-text-muted);
}

.completion-box {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  padding: 12px 16px;
  border-radius: 14px;
  border: 1px solid var(--color-primary-border);
  background: linear-gradient(180deg, #ffffff 0%, #f5f8ff 100%);
}

.comp-label {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--color-text-sub);
}

.comp-val {
  font-size: 23px;
  font-weight: 800;
  color: var(--color-primary);
  font-variant-numeric: tabular-nums;
}

.comp-sub {
  font-size: 12px;
  color: var(--color-text-sub);
}

.desc-box {
  padding: 18px 20px;
  border-radius: 14px;
  border: 1px solid var(--color-border);
  background: #fafcff;
  margin-bottom: 14px;
  font-size: 14.5px;
  line-height: 1.75;
  overflow-x: auto;
}

.trail-video-panel {
  margin-bottom: 18px;
}

.edge-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.sub-title {
  margin: 0 0 10px;
  font-size: 14px;
  font-weight: 800;
}

.empty-sm {
  margin: 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
}

.chip-wrap {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.concept-chip {
  padding: 7px 13px;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 700;
  transition: transform 0.12s ease;
}

.concept-chip:hover {
  transform: translateY(-1px);
}

.chip-prev {
  background: var(--color-warn-bg);
  color: var(--color-warn);
}

.chip-next {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.problems-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.section-title {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
}

.diff-tabs {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.diff-tab {
  min-height: 36px;
  padding: 5px 13px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.diff-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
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
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  padding: 15px 16px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: #fafcff;
}

.row-left {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  flex: 1;
  min-width: 0;
}

.status-dot {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 800;
  flex-shrink: 0;
  margin-top: 2px;
}

.dot-ok {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.dot-wrong {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.dot-none {
  background: var(--color-surface-subtle);
  color: var(--color-text-muted);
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
  margin-bottom: 6px;
}

.tag {
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-size: 11.5px;
  font-weight: 700;
}

.tag-sub {
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
}

.attempt-text {
  font-size: 12px;
  color: var(--color-text-muted);
}

.row-preview {
  font-size: 14px;
  line-height: 1.6;
  overflow-x: auto;
}

.btn-sm {
  min-height: 38px;
  padding: 0 14px;
  font-size: 13.5px;
}

@media (max-width: 768px) {
  .edge-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .completion-box {
    width: 100%;
    align-items: flex-start;
  }

  .problem-row {
    flex-direction: column;
    align-items: stretch;
    gap: 12px;
  }

  .solve-btn {
    width: 100%;
  }
}
</style>
