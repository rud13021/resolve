<script setup>
import { computed, ref, watch } from 'vue'
import { getAdminLearningStats } from '@/api/admin'
import AdminBarList from '@/components/admin/AdminBarList.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { getAdminErrorMessage } from '@/utils/error'

/**
 * 학습 통계: 영역별 평균 정답률(막대), 정답률이 낮은 개념 TOP 10(최소 풀이 수 선택), 학교급 · 학년별 활성 회원 분포.
 * 전체 풀이 기록 집계만 보여 준다. (개별 회원 기록은 보이지 않는다)
 */
const MIN_OPTIONS = ['5', '10', '20', '50', '100']

const { pick, updateQuery } = useAdminQuery()
const minAttempts = computed(() => Number(pick('min', MIN_OPTIONS) ?? 10))

const stats = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getAdminLearningStats(minAttempts.value)
    stats.value = data
  } catch (error) {
    errorMessage.value = getAdminErrorMessage(error, '학습 통계를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}
watch(minAttempts, load, { immediate: true })

const categoryItems = computed(() =>
  [...(stats.value?.categories ?? [])]
    .sort((a, b) => a.correctRate - b.correctRate)
    .map((c) => ({
      key: c.category,
      label: c.category,
      sub: `풀이 ${c.attempts.toLocaleString()}건 · ${c.learners.toLocaleString()}명`,
      value: c.correctRate,
      display: `${c.correctRate}%`,
    })),
)

const totalAttempts = computed(() =>
  (stats.value?.categories ?? []).reduce((sum, c) => sum + c.attempts, 0),
)

const learnerTotal = computed(() =>
  (stats.value?.learners ?? []).reduce(
    (acc, g) => ({ members: acc.members + g.members, active: acc.active + g.activeLearners }),
    { members: 0, active: 0 },
  ),
)
const maxMembers = computed(() =>
  Math.max(1, ...(stats.value?.learners ?? []).map((g) => g.members)),
)
const pct = (part, whole) => (whole ? Math.round((part / whole) * 1000) / 10 : 0)
</script>

<template>
  <section class="learning-page">
    <p class="lead">전체 회원의 풀이 기록을 모은 값이에요. 비활성 문제의 풀이도 들어가요.</p>

    <p v-if="errorMessage" class="alert alert-error" role="alert">
      {{ errorMessage }}
      <button type="button" class="btn-link" @click="load">다시 시도</button>
    </p>

    <div v-if="loading && !stats" class="skeleton page-skeleton" />

    <template v-else-if="stats">
      <div class="grid-2" :class="{ dimmed: loading }">
        <section class="card" aria-labelledby="category-title">
          <h2 id="category-title" class="section-title">
            영역별 평균 정답률
            <span class="title-note">풀이 {{ totalAttempts.toLocaleString() }}건</span>
          </h2>
          <p v-if="!categoryItems.length" class="empty">아직 풀이 기록이 없어요.</p>
          <AdminBarList
            v-else
            :items="categoryItems"
            :max="100"
            label="영역별 평균 정답률 (낮은 순)"
          />
          <p class="note">정답률이 낮은 영역이 위에 와요.</p>
        </section>

        <section class="card" aria-labelledby="learner-title">
          <h2 id="learner-title" class="section-title">
            학교급 · 학년별 회원
            <span class="title-note">
              활성 회원 {{ learnerTotal.members.toLocaleString() }}명 · 최근
              {{ stats.activeDays }}일 학습 {{ learnerTotal.active.toLocaleString() }}명
            </span>
          </h2>
          <p v-if="!stats.learners.length" class="empty">활성 회원이 없어요.</p>
          <table v-else class="table learner-table">
            <thead>
              <tr>
                <th scope="col">학교급 · 학년</th>
                <th scope="col">분포</th>
                <th scope="col" class="num">회원</th>
                <th scope="col" class="num">학습 중</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="group in stats.learners"
                :key="`${group.schoolLevel}-${group.grade ?? ''}`"
              >
                <th scope="row">
                  {{ group.schoolLevel }}
                  <span class="muted">{{ group.grade ?? '학년 미입력' }}</span>
                </th>
                <td class="bar-cell">
                  <div
                    class="part-track"
                    :style="{ width: `${(group.members / maxMembers) * 100}%` }"
                    aria-hidden="true"
                  >
                    <span
                      class="part-fill"
                      :style="{ width: `${pct(group.activeLearners, group.members)}%` }"
                    />
                  </div>
                </td>
                <td class="num">{{ group.members.toLocaleString() }}</td>
                <td class="num">
                  {{ group.activeLearners.toLocaleString() }}
                  <span class="muted">({{ pct(group.activeLearners, group.members) }}%)</span>
                </td>
              </tr>
            </tbody>
          </table>
          <ul class="legend" aria-hidden="true">
            <li><span class="swatch track" />회원</li>
            <li><span class="swatch fill" />최근 {{ stats.activeDays }}일 안에 문제를 푼 회원</li>
          </ul>
          <p class="note">일반 회원 중 활성(정지 · 탈퇴 아님) 회원만 세요.</p>
        </section>
      </div>

      <section class="card" aria-labelledby="concept-title" :class="{ dimmed: loading }">
        <header class="section-head">
          <h2 id="concept-title" class="section-title">정답률이 낮은 개념 TOP 10</h2>
          <label class="min-select">
            최소 풀이 수
            <select
              class="input"
              :value="String(minAttempts)"
              @change="
                updateQuery(
                  { min: $event.target.value === '10' ? undefined : $event.target.value },
                  { replace: true },
                )
              "
            >
              <option v-for="option in MIN_OPTIONS" :key="option" :value="option">
                {{ option }}회 이상
              </option>
            </select>
          </label>
        </header>
        <p v-if="!stats.weakConcepts.length" class="empty">
          풀이 수가 {{ stats.minAttempts }}회 이상인 개념이 아직 없어요. 최소 풀이 수를 낮춰 보세요.
        </p>
        <table v-else class="table">
          <thead>
            <tr>
              <th scope="col" class="rank">순위</th>
              <th scope="col">개념</th>
              <th scope="col">학제 · 학기</th>
              <th scope="col" class="num">풀이</th>
              <th scope="col" class="num">학습자</th>
              <th scope="col" class="rate-col">정답률</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(concept, index) in stats.weakConcepts" :key="concept.conceptId">
              <td class="rank">{{ index + 1 }}</td>
              <th scope="row">
                {{ concept.conceptName }}
                <span class="muted">#{{ concept.conceptId }}</span>
              </th>
              <td class="muted semester">{{ concept.semester }}</td>
              <td class="num">{{ concept.attempts.toLocaleString() }}</td>
              <td class="num">{{ concept.learners.toLocaleString() }}</td>
              <td class="rate-col">
                <div class="rate">
                  <span class="rate-track" aria-hidden="true">
                    <span class="rate-fill" :style="{ width: `${concept.correctRate}%` }" />
                  </span>
                  <strong>{{ concept.correctRate }}%</strong>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </section>
    </template>
  </section>
</template>

<style scoped>
.learning-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
  max-width: 1400px;
}

.lead {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
}

.page-skeleton {
  height: 520px;
}

.grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
  align-items: start;
}

.dimmed {
  opacity: 0.6;
  transition: opacity 0.15s ease;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.section-title {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0 0 14px;
  font-size: 16px;
}

.section-head .section-title {
  margin: 0;
}

.title-note {
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 600;
}

.empty,
.note {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 13px;
}

.note {
  margin-top: 12px;
}

.muted {
  color: var(--color-text-muted);
  font-size: 12.5px;
  font-weight: 400;
}

/* .table 스타일은 AdminTable 안에만 있어서 이 화면의 표에 따로 준다 */
.table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.table th,
.table td {
  padding: 10px 12px;
  border-bottom: 1px solid var(--color-border);
  vertical-align: middle;
}

.table thead th {
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 700;
  text-align: left;
  white-space: nowrap;
}

.table tbody tr:last-child th,
.table tbody tr:last-child td {
  border-bottom: none;
}

.table thead th.num,
.num {
  text-align: right;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

th[scope='row'] {
  font-weight: 600;
  text-align: left;
}

.bar-cell {
  width: 40%;
}

.part-track {
  height: 12px;
  min-width: 4px;
  overflow: hidden;
  border-radius: 4px;
  background: var(--color-primary-border);
}

.part-fill {
  display: block;
  height: 100%;
  background: var(--color-primary);
}

.legend {
  display: flex;
  gap: 16px;
  margin: 10px 0 0;
  padding: 0;
  list-style: none;
  color: var(--color-text-sub);
  font-size: 12.5px;
}

.legend li {
  display: flex;
  align-items: center;
  gap: 6px;
}

.swatch {
  width: 10px;
  height: 10px;
  border-radius: 3px;
}

.swatch.track {
  background: var(--color-primary-border);
}

.swatch.fill {
  background: var(--color-primary);
}

.min-select {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--color-text-sub);
  font-size: 13.5px;
}

.min-select .input {
  width: auto;
}

.semester {
  white-space: nowrap;
}

.rank {
  width: 56px;
  color: var(--color-text-sub);
  font-variant-numeric: tabular-nums;
}

.rate-col {
  width: 220px;
}

.rate {
  display: flex;
  align-items: center;
  gap: 10px;
}

.rate-track {
  flex: 1;
  height: 10px;
  overflow: hidden;
  border-radius: 4px;
  background: var(--color-surface-subtle);
}

.rate-fill {
  display: block;
  height: 100%;
  background: var(--color-primary);
}

.rate strong {
  width: 52px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

@media (max-width: 1279px) {
  .grid-2 {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
