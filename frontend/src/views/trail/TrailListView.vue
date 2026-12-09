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

    <div class="school-tabs">
      <button v-for="s in SCHOOLS" :key="s || 'all'" type="button" class="school-tab"
        :class="{ active: selectedSchool === s }" @click="selectSchool(s)">
        {{ s || '전체 학교급' }}
      </button>
    </div>

    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>
    <p v-else-if="loading" class="state-box">개념 트레일을 불러오는 중…</p>
    <p v-else-if="trails.length === 0" class="state-box">표시할 개념 트레일이 없습니다.</p>

    <div v-else class="trail-grid">
      <article v-for="trail in trails" :key="trail.category" class="trail-card"
        :class="{ recommended: trail.recommended }">
        <div class="card-top">
          <h2 class="trail-title">{{ trail.category }}</h2>
          <span v-if="trail.recommended" class="rec-badge">우선 추천</span>
        </div>

        <div class="stats-row">
          <span>전체 개념 <strong>{{ trail.totalConcepts }}</strong>개</span>
          <span>정복 <strong>{{ trail.masteredConcepts }}</strong>개</span>
          <span v-if="trail.weakConcepts > 0" class="weak-text">
            보완 필요 <strong>{{ trail.weakConcepts }}</strong>개
          </span>
          <span>총 {{ trail.totalProblems }}문항</span>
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
          }" class="btn btn-primary btn-full">
            로드맵 열기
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

.page-title {
  margin: 0 0 6px;
  font-size: 26px;
}

.page-sub {
  margin: 0;
  font-size: 14px;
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
  padding: 7px 16px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.school-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.state-box {
  padding: 48px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  text-align: center;
  color: var(--color-text-sub);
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
  padding: 20px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.trail-card.recommended {
  border-color: var(--color-primary);
  box-shadow: 0 4px 16px rgba(37, 99, 235, 0.08);
}

.card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.trail-title {
  margin: 0;
  font-size: 20px;
}

.rec-badge {
  padding: 3px 10px;
  border-radius: 999px;
  background: #fff4e6;
  color: #d9480f;
  font-size: 12px;
  font-weight: 700;
}

.stats-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.weak-text {
  color: #c92a2a;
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
}

.progress-track {
  height: 8px;
  border-radius: 999px;
  background: var(--color-bg);
  overflow: hidden;
}

.progress-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--color-primary);
  transition: width 0.25s ease;
}

.next-box {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
  border-radius: var(--radius);
  background: var(--color-bg);
}

.next-label {
  font-size: 11px;
  font-weight: 700;
  color: var(--color-text-sub);
}

.next-link {
  font-size: 14px;
  font-weight: 700;
  color: var(--color-primary);
  text-decoration: none;
}

.next-link:hover {
  text-decoration: underline;
}

.card-actions {
  margin-top: auto;
}

.btn-full {
  width: 100%;
  justify-content: center;
}

@media (max-width: 768px) {
  .trail-grid {
    grid-template-columns: 1fr;
  }
}
</style>
