<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getTrailDetail } from '@/api/trail'
import MathContent from '@/components/common/MathContent.vue'
import { getErrorMessage } from '@/utils/error'

const route = useRoute()

const category = computed(() => String(route.params.category || ''))
const school = computed(() => (route.query.school ? String(route.query.school) : ''))

const trail = ref(null)
const statusFilter = ref('ALL')
const loading = ref(false)
const errorMessage = ref('')

const filteredNodes = computed(() => {
  const nodes = trail.value?.nodes ?? []
  if (statusFilter.value === 'ALL') return nodes
  return nodes.filter((n) => n.masteryStatus === statusFilter.value)
})

const STATUS_LABEL = {
  MASTERED: '정복 완료',
  WEAK: '보완 필요',
  UNTRIED: '미도전',
}

async function fetchDetail() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getTrailDetail(category.value, school.value || undefined)
    trail.value = data
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '트레일 로드맵을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch([category, school], fetchDetail, { immediate: true })
</script>

<template>
  <section class="trail-detail-page">
    <div class="top-nav">
      <RouterLink :to="{ name: 'trails' }" class="back-link">← 전체 트레일로</RouterLink>
    </div>

    <p v-if="loading" class="state-box">로드맵을 불러오는 중…</p>
    <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <template v-else-if="trail">
      <header class="summary-card">
        <div class="summary-head">
          <div>
            <span v-if="trail.school" class="school-pill">{{ trail.school }}</span>
            <h1 class="page-title">{{ trail.category }} 개념 트레일</h1>
            <p class="page-sub">
              전체 {{ trail.totalConcepts }}단계 중 <strong>{{ trail.masteredConcepts }}</strong>단계 정복 ·
              보완 필요 <strong class="weak-num">{{ trail.weakConcepts }}</strong>단계
            </p>
          </div>
          <RouterLink v-if="trail.nextStepConceptId" :to="{
            name: 'trail-node',
            params: { conceptId: trail.nextStepConceptId },
            query: school ? { school } : undefined,
          }" class="btn btn-primary">
            추천 단계 바로 시작 →
          </RouterLink>
        </div>

        <div class="progress-track">
          <div class="progress-fill" :style="{ width: `${Math.min(100, trail.progressRate)}%` }"></div>
        </div>

        <div class="filter-tabs">
          <button v-for="tab in [
            { key: 'ALL', label: `전체 (${trail.totalConcepts})` },
            { key: 'WEAK', label: `보완 필요 (${trail.weakConcepts})` },
            { key: 'UNTRIED', label: '미도전' },
            { key: 'MASTERED', label: `정복 완료 (${trail.masteredConcepts})` },
          ]" :key="tab.key" type="button" class="filter-tab" :class="{ active: statusFilter === tab.key }"
            @click="statusFilter = tab.key">
            {{ tab.label }}
          </button>
        </div>
      </header>

      <p v-if="filteredNodes.length === 0" class="state-box">해당 상태의 개념 단계가 없습니다.</p>

      <ol v-else class="roadmap-list">
        <li v-for="node in filteredNodes" :key="node.conceptId" class="step-card" :class="[
          `status-${node.masteryStatus.toLowerCase()}`,
          { highlight: node.conceptId === trail.nextStepConceptId },
        ]">
          <div class="step-num">{{ node.stepOrder }}</div>

          <div class="step-body">
            <div class="step-meta">
              <span class="pill pill-school">{{ node.school }} {{ node.grade }}</span>
              <span class="pill pill-semester">{{ node.semester }}</span>
              <span class="pill" :class="`pill-${node.masteryStatus.toLowerCase()}`">
                {{ STATUS_LABEL[node.masteryStatus] ?? node.masteryStatus }}
              </span>
              <span v-if="node.conceptId === trail.nextStepConceptId" class="pill pill-next">
                지금 도전 추천
              </span>
            </div>

            <h2 class="step-title">
              <MathContent :content="node.conceptName" inline />
            </h2>
            <p v-if="node.chapter" class="step-chapter">{{ node.chapter }}</p>

            <div class="step-stats">
              <span>연습 문제 {{ node.problemCount }}문항</span>
              <span>선수 개념 {{ node.prerequisiteCount }}개 연결</span>
              <span v-if="node.solvedCount > 0">
                내 성적: {{ node.correctCount }}/{{ node.solvedCount }} ({{ node.accuracyRate }}%)
              </span>
            </div>
          </div>

          <RouterLink :to="{
            name: 'trail-node',
            params: { conceptId: node.conceptId },
            query: school ? { school } : undefined,
          }" class="btn btn-secondary btn-sm">
            학습하기 →
          </RouterLink>
        </li>
      </ol>
    </template>
  </section>
</template>

<style scoped>
.trail-detail-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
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
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  text-align: center;
  color: var(--color-text-sub);
}

.summary-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 22px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.summary-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.school-pill {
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
  margin: 0 0 4px;
  font-size: 24px;
}

.page-sub {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.weak-num {
  color: #c92a2a;
}

.progress-track {
  height: 10px;
  border-radius: 999px;
  background: var(--color-bg);
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--color-primary);
}

.filter-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-tab {
  padding: 6px 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.filter-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.roadmap-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.step-card {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px 18px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.step-card.highlight {
  border-color: var(--color-primary);
  box-shadow: 0 2px 12px rgba(37, 99, 235, 0.1);
}

.step-num {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  background: var(--color-bg);
  border: 1.5px solid var(--color-border);
  font-size: 14px;
  font-weight: 800;
  flex-shrink: 0;
}

.status-mastered .step-num {
  background: #ebfbee;
  border-color: #69db7c;
  color: #2b8a3e;
}

.status-weak .step-num {
  background: #fff5f5;
  border-color: #ffa8a8;
  color: #c92a2a;
}

.step-body {
  flex: 1;
  min-width: 0;
}

.step-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 6px;
}

.pill {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
}

.pill-school {
  background: #f1f3f5;
  color: #495057;
}

.pill-semester {
  background: #e7f5ff;
  color: #1971c2;
}

.pill-mastered {
  background: #ebfbee;
  color: #2b8a3e;
}

.pill-weak {
  background: #fff5f5;
  color: #c92a2a;
}

.pill-untried {
  background: #f8f9fa;
  color: var(--color-text-sub);
  border: 1px solid var(--color-border);
}

.pill-next {
  background: #fff4e6;
  color: #d9480f;
}

.step-title {
  margin: 0;
  font-size: 17px;
}

.step-chapter {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--color-text-sub);
}

.step-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 8px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.btn-sm {
  height: 36px;
  padding: 0 14px;
  font-size: 13px;
  white-space: nowrap;
}

@media (max-width: 640px) {
  .step-card {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
