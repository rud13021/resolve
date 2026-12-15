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

function arcadeGameForCategory(cat) {
  if (!cat) return 'mathle'
  if (cat.includes('기하')) return 'geo'
  if (cat.includes('확률') || cat.includes('통계')) return 'stats'
  if (cat.includes('함수') || cat.includes('미적분') || cat.includes('수열')) return 'graph'
  if (cat.includes('대학')) return 'sprint'
  return 'mathle'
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
      <RouterLink :to="{ name: 'trails' }" class="back-link">
        <span aria-hidden="true">←</span>
        전체 트레일로
      </RouterLink>
      <RouterLink :to="{ name: 'arcade', query: { game: arcadeGameForCategory(category) } }"
        class="btn btn-secondary btn-sm">
        🎮 이 영역 워밍업 게임 →
      </RouterLink>
    </div>

    <div v-if="loading" class="card">
      <div class="skeleton" style="height: 28px; width: 45%; margin-bottom: 12px"></div>
      <div class="skeleton" style="height: 12px; width: 100%; margin-bottom: 18px"></div>
      <div class="skeleton" style="height: 76px; width: 100%"></div>
    </div>

    <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <template v-else-if="trail">
      <header class="summary-card">
        <div class="summary-head">
          <div>
            <span v-if="trail.school" class="school-pill">{{ trail.school }}</span>
            <h1 class="page-title">{{ trail.category }} 개념 트레일</h1>
            <p class="page-sub">
              전체 {{ trail.totalConcepts }}단계 중
              <strong class="ok-num">{{ trail.masteredConcepts }}</strong>단계 정복 ·
              보완 필요 <strong class="weak-num">{{ trail.weakConcepts }}</strong>단계
            </p>
          </div>
          <RouterLink v-if="trail.nextStepConceptId" :to="{
            name: 'trail-node',
            params: { conceptId: trail.nextStepConceptId },
            query: school ? { school } : undefined,
          }" class="btn btn-primary start-btn">
            추천 단계 바로 시작 →
          </RouterLink>
        </div>

        <div class="progress-wrap">
          <div class="progress-track">
            <div class="progress-fill" :style="{ width: `${Math.min(100, trail.progressRate)}%` }"></div>
          </div>
          <span class="progress-pct">{{ trail.progressRate }}%</span>
        </div>

        <div class="filter-tabs" role="tablist">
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
              <span>선수 개념 {{ node.prerequisiteCount }}개</span>
              <span v-if="node.solvedCount > 0" class="stat-acc">
                내 성적 {{ node.correctCount }}/{{ node.solvedCount }} ({{ node.accuracyRate }}%)
              </span>
            </div>
          </div>

          <RouterLink :to="{
            name: 'trail-node',
            params: { conceptId: node.conceptId },
            query: school ? { school } : undefined,
          }" class="btn btn-secondary btn-sm step-btn">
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

.summary-card {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 24px;
  border: 1px solid var(--color-primary-border);
  border-radius: 18px;
  background: linear-gradient(135deg, #ffffff 0%, #f5f8ff 100%);
  box-shadow: var(--shadow-xs);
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
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 12px;
  font-weight: 700;
}

.page-sub {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.ok-num {
  color: var(--color-success);
}

.weak-num {
  color: var(--color-danger);
}

.progress-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
}

.progress-track {
  flex: 1;
  height: 10px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2f54eb 0%, #6d28d9 100%);
}

.progress-pct {
  font-size: 13.5px;
  font-weight: 800;
  color: var(--color-primary);
  font-variant-numeric: tabular-nums;
}

.filter-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-tab {
  min-height: 36px;
  padding: 6px 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.filter-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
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
  padding: 18px 20px;
  border: 1px solid var(--color-border);
  border-radius: 16px;
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
  transition:
    border-color 0.15s ease,
    box-shadow 0.15s ease;
}

.step-card:hover {
  border-color: var(--color-primary-border);
  box-shadow: var(--shadow-sm);
}

.step-card.highlight {
  border-color: var(--color-primary);
  background: #fafcff;
}

.step-num {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: var(--color-bg);
  border: 1.5px solid var(--color-border);
  font-size: 14px;
  font-weight: 800;
  flex-shrink: 0;
}

.status-mastered .step-num {
  background: var(--color-success-bg);
  border-color: #a7f3d0;
  color: var(--color-success);
}

.status-weak .step-num {
  background: var(--color-danger-bg);
  border-color: #fecaca;
  color: var(--color-danger);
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
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 700;
}

.pill-school {
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
}

.pill-semester {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.pill-mastered {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.pill-weak {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.pill-untried {
  background: var(--color-bg);
  color: var(--color-text-muted);
  border: 1px solid var(--color-border);
}

.pill-next {
  background: var(--color-warn-bg);
  color: var(--color-warn);
}

.step-title {
  margin: 0;
  font-size: 17px;
  font-weight: 800;
}

.step-chapter {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: var(--color-text-muted);
}

.step-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 8px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.stat-acc {
  font-weight: 700;
  color: var(--color-text);
}

.btn-sm {
  min-height: 38px;
  padding: 0 14px;
  font-size: 13.5px;
}

.top-nav {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}


@media (max-width: 640px) {
  .summary-card {
    padding: 18px 16px;
  }

  .start-btn,
  .step-btn {
    width: 100%;
  }

  .step-card {
    flex-direction: column;
    align-items: flex-start;
    padding: 16px;
    gap: 12px;
  }
}
</style>
