<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { getTrails } from '@/api/trail'
import MathContent from '@/components/common/MathContent.vue'
import { getErrorMessage } from '@/utils/error'

const SCHOOLS = ['', '중학교', '고등학교', '대학교']

const selectedSchool = ref('')
const trails = ref([])
const loading = ref(false)
const errorMessage = ref('')

async function fetchTrails() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getTrails(selectedSchool.value || undefined)
    trails.value = data ?? []
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '개념 트레일 목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

function selectSchool(school) {
  selectedSchool.value = school
  fetchTrails()
}

onMounted(fetchTrails)
</script>

<template>
  <section class="trail-page">
    <div class="page-head">
      <div>
        <span class="page-kicker">CONCEPT ROADMAP</span>
        <h1 class="page-title">단계별 개념 트레일</h1>
        <p class="page-sub">
          영역별 수학 개념을 학년·학기순 로드맵으로 정복하고, 취약 개념 구멍을 단계별로 메워보세요.
        </p>
      </div>
      <div class="head-actions">
        <RouterLink :to="{ name: 'diagnostic' }" class="btn btn-primary">3분 개념 진단</RouterLink>
        <RouterLink :to="{ name: 'problems' }" class="btn btn-secondary">전체 문제은행</RouterLink>
      </div>
    </div>

    <div class="school-tabs" role="tablist" aria-label="학교급 필터">
      <button v-for="s in SCHOOLS" :key="s || 'all'" type="button" class="school-tab"
        :class="{ active: selectedSchool === s }" @click="selectSchool(s)">
        {{ s || '전체 학교급' }}
      </button>
    </div>

    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <div v-else-if="loading" class="trail-grid">
      <div v-for="n in 4" :key="n" class="card">
        <div class="skeleton" style="height: 24px; width: 50%; margin-bottom: 14px"></div>
        <div class="skeleton" style="height: 16px; width: 75%; margin-bottom: 14px"></div>
        <div class="skeleton" style="height: 10px; width: 100%; margin-bottom: 18px"></div>
        <div class="skeleton" style="height: 44px; width: 100%"></div>
      </div>
    </div>

    <p v-else-if="trails.length === 0" class="state-box">표시할 개념 트레일이 없습니다.</p>

    <div v-else class="trail-grid">
      <article v-for="trail in trails" :key="trail.category" class="trail-card"
        :class="{ recommended: trail.recommended }">
        <div class="card-top">
          <h2 class="trail-title">{{ trail.category }}</h2>
          <span v-if="trail.recommended" class="rec-badge">우선 추천</span>
        </div>

        <div class="stats-row">
          <span class="stat-pill">개념 <strong>{{ trail.totalConcepts }}</strong></span>
          <span class="stat-pill stat-ok">정복 <strong>{{ trail.masteredConcepts }}</strong></span>
          <span v-if="trail.weakConcepts > 0" class="stat-pill stat-weak">
            보완 <strong>{{ trail.weakConcepts }}</strong>
          </span>
          <span class="stat-pill">총 {{ trail.totalProblems }}문항</span>
        </div>

        <div class="progress-wrap">
          <div class="progress-head">
            <span>트레일 정복률</span>
            <strong>{{ trail.progressRate }}%</strong>
          </div>
          <div class="progress-track">
            <div class="progress-fill" :style="{ width: `${Math.min(100, trail.progressRate)}%` }"></div>
          </div>
        </div>

        <div v-if="trail.nextConceptId" class="next-box">
          <span class="next-label">다음 추천 단계</span>
          <RouterLink :to="{
            name: 'trail-node',
            params: { conceptId: trail.nextConceptId },
            query: selectedSchool ? { school: selectedSchool } : undefined,
          }" class="next-link">
            <MathContent :content="trail.nextConceptName" inline /> →
          </RouterLink>
        </div>

        <div class="card-actions">
          <RouterLink :to="{
            name: 'trail-detail',
            params: { category: trail.category },
            query: selectedSchool ? { school: selectedSchool } : undefined,
          }" class="btn btn-primary btn-block">
            로드맵 열기 →
          </RouterLink>
        </div>
      </article>
    </div>
  </section>
</template>

<style scoped>
.trail-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 16px;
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

.head-actions {
  display: flex;
  gap: 8px;
}

.school-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.school-tab {
  min-height: 40px;
  padding: 7px 16px;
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

.school-tab:hover {
  border-color: var(--color-primary-border);
  color: var(--color-text);
}

.school-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
}

.trail-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.trail-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 22px 24px;
  border: 1px solid var(--color-border);
  border-radius: 18px;
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
  transition:
    transform 0.16s ease,
    box-shadow 0.16s ease,
    border-color 0.16s ease;
}

.trail-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-md);
}

.trail-card.recommended {
  border-color: var(--color-primary-border);
  background: linear-gradient(180deg, #ffffff 0%, #f8faff 100%);
  box-shadow: var(--shadow-sm);
}

.card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}

.trail-title {
  margin: 0;
  font-size: 20px;
  font-weight: 800;
}

.rec-badge {
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-size: 12px;
  font-weight: 800;
  white-space: nowrap;
}

.stats-row {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.stat-pill {
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font-size: 12.5px;
  font-weight: 600;
}

.stat-ok {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.stat-weak {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.progress-wrap {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.progress-head {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: var(--color-text-sub);
}

.progress-head strong {
  color: var(--color-primary);
  font-variant-numeric: tabular-nums;
}

.progress-track {
  height: 9px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2f54eb 0%, #6d28d9 100%);
  transition: width 0.25s ease;
}

.next-box {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
}

.next-label {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--color-text-muted);
}

.next-link {
  font-size: 14px;
  font-weight: 700;
  color: var(--color-primary);
}

.next-link:hover {
  text-decoration: underline;
}

.card-actions {
  margin-top: auto;
}

@media (max-width: 768px) {
  .trail-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .head-actions {
    width: 100%;
  }

  .head-actions .btn {
    flex: 1;
  }

  .trail-card {
    padding: 18px 16px;
  }
}
</style>
