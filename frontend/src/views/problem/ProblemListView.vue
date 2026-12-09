<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getProblemFilters, getProblems } from '@/api/problem'
import AppPagination from '@/components/common/AppPagination.vue'
import MathContent from '@/components/common/MathContent.vue'
import { getErrorMessage } from '@/utils/error'
import { formatMathPreview } from '@/utils/mathPreview'

const route = useRoute()
const router = useRouter()

const filters = reactive({
  school: '',
  category: '',
  difficulty: '',
  problemType: '',
  keyword: '',
})

const filterOptions = reactive({
  schools: ['중학교', '고등학교', '대학교'],
  categories: [],
  difficulties: ['하', '중', '상'],
  problemTypes: ['객관식', '주관식'],
})

const problems = ref([])
const page = ref(0)
const totalPages = ref(0)
const totalElements = ref(0)
const loading = ref(false)
const errorMessage = ref('')

function syncFromQuery() {
  filters.school = route.query.school || ''
  filters.category = route.query.category || ''
  filters.difficulty = route.query.difficulty || ''
  filters.problemType = route.query.problemType || ''
  filters.keyword = route.query.keyword || ''
  page.value = Number(route.query.page || 0)
}

function pushQuery(targetPage = 0) {
  const query = {}
  if (filters.school) query.school = filters.school
  if (filters.category) query.category = filters.category
  if (filters.difficulty) query.difficulty = filters.difficulty
  if (filters.problemType) query.problemType = filters.problemType
  if (filters.keyword.trim()) query.keyword = filters.keyword.trim()
  if (targetPage > 0) query.page = String(targetPage)
  router.push({ name: 'problems', query })
}

function resetFilters() {
  filters.school = ''
  filters.category = ''
  filters.difficulty = ''
  filters.problemType = ''
  filters.keyword = ''
  router.push({ name: 'problems' })
}

async function fetchFilters() {
  try {
    const { data } = await getProblemFilters()
    if (data?.schools?.length) filterOptions.schools = data.schools
    if (data?.categories?.length) filterOptions.categories = data.categories
    if (data?.difficulties?.length) filterOptions.difficulties = data.difficulties
    if (data?.problemTypes?.length) filterOptions.problemTypes = data.problemTypes
  } catch {
    // 기본 필터 선택지 유지
  }
}

async function fetchList() {
  loading.value = true
  errorMessage.value = ''
  try {
    const params = { page: page.value, size: 12 }
    if (filters.school) params.school = filters.school
    if (filters.category) params.category = filters.category
    if (filters.difficulty) params.difficulty = filters.difficulty
    if (filters.problemType) params.problemType = filters.problemType
    if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
    if (route.query.conceptId) params.conceptId = Number(route.query.conceptId)

    const { data } = await getProblems(params)
    problems.value = data.content ?? []
    totalPages.value = data.totalPages ?? 0
    totalElements.value = data.totalElements ?? 0
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '문제 목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

function previewQuestion(raw) {
  return formatMathPreview(raw, 130)
}

function diffClass(difficulty) {
  if (difficulty === '하') return 'diff-easy'
  if (difficulty === '상') return 'diff-hard'
  return 'diff-mid'
}

watch(
  () => route.query,
  () => {
    syncFromQuery()
    fetchList()
  },
  { immediate: true },
)

onMounted(fetchFilters)
</script>

<template>
  <section class="problem-list-page">
    <div class="page-head">
      <div>
        <span class="page-kicker">PROBLEM BANK</span>
        <h1 class="page-title">수학 문제은행</h1>
        <p class="page-sub">
          중·고·대학 1,951문항 · 풀고 틀리면 선수 개념 역추적과 손글씨 AI 첨삭까지 한 번에 연결돼요.
        </p>
      </div>
      <div class="head-actions">
        <RouterLink :to="{ name: 'diagnostic' }" class="btn btn-primary">
          3분 개념 진단
        </RouterLink>
        <RouterLink :to="{ name: 'trails' }" class="btn btn-secondary">
          개념 트레일
        </RouterLink>
      </div>
    </div>

    <form class="card filter-card" @submit.prevent="pushQuery(0)">
      <div class="filter-row">
        <select v-model="filters.school" class="input select" aria-label="학교급" @change="pushQuery(0)">
          <option value="">전체 학교급</option>
          <option v-for="s in filterOptions.schools" :key="s" :value="s">{{ s }}</option>
        </select>

        <select v-model="filters.category" class="input select" aria-label="영역" @change="pushQuery(0)">
          <option value="">전체 영역</option>
          <option v-for="c in filterOptions.categories" :key="c" :value="c">{{ c }}</option>
        </select>

        <select v-model="filters.difficulty" class="input select" aria-label="난이도" @change="pushQuery(0)">
          <option value="">전체 난이도</option>
          <option v-for="d in filterOptions.difficulties" :key="d" :value="d">난이도 {{ d }}</option>
        </select>

        <select v-model="filters.problemType" class="input select" aria-label="문제 유형" @change="pushQuery(0)">
          <option value="">전체 유형</option>
          <option v-for="t in filterOptions.problemTypes" :key="t" :value="t">{{ t }}</option>
        </select>
      </div>

      <div class="search-row">
        <input v-model="filters.keyword" type="text" class="input search-input"
          placeholder="개념명, 성취기준, 문제 키워드로 검색하세요 (예: 도수분포표, 미분, 이차방정식)" />
        <div class="search-btns">
          <button type="submit" class="btn btn-primary">검색</button>
          <button type="button" class="btn btn-secondary" @click="resetFilters">초기화</button>
        </div>
      </div>
    </form>

    <div class="result-meta">
      <span>총 <strong>{{ totalElements.toLocaleString() }}</strong>문항</span>
      <span v-if="route.query.conceptId" class="concept-filter-tag">
        개념 ID #{{ route.query.conceptId }} 필터 적용 중
      </span>
    </div>

    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <div v-else-if="loading" class="problem-grid">
      <div v-for="n in 6" :key="n" class="card">
        <div class="skeleton" style="height: 20px; width: 65%; margin-bottom: 12px"></div>
        <div class="skeleton" style="height: 16px; width: 42%; margin-bottom: 12px"></div>
        <div class="skeleton" style="height: 52px; width: 100%; margin-bottom: 14px"></div>
        <div class="skeleton" style="height: 16px; width: 35%"></div>
      </div>
    </div>

    <div v-else-if="problems.length === 0" class="state-box">
      <p class="empty-title">조건에 맞는 문제가 없습니다.</p>
      <button type="button" class="btn btn-secondary" @click="resetFilters">필터 초기화</button>
    </div>

    <div v-else class="problem-grid">
      <RouterLink v-for="item in problems" :key="item.problemId"
        :to="{ name: 'problem-solve', params: { problemId: item.problemId } }" class="problem-card">
        <div class="card-tags">
          <span class="tag tag-school">{{ item.school }} {{ item.grade }}</span>
          <span class="tag tag-category">{{ item.category }}</span>
          <span class="tag" :class="diffClass(item.difficulty)">난이도 {{ item.difficulty }}</span>
          <span class="tag tag-type">{{ item.problemType }}</span>
        </div>

        <div class="card-concept">
          핵심 개념 ·
          <MathContent :content="item.conceptName" inline />
        </div>

        <MathContent :content="previewQuestion(item.questionText)" class="card-preview" />

        <div class="card-foot">
          <span class="code">#{{ item.problemId }} · {{ item.problemCode }}</span>
          <span class="go-solve">풀어보기 →</span>
        </div>
      </RouterLink>
    </div>

    <AppPagination :page="page" :total-pages="totalPages" @change="pushQuery" />
  </section>
</template>

<style scoped>
.problem-list-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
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
  color: var(--color-text-sub);
  font-size: 14.5px;
}

.head-actions {
  display: flex;
  gap: 8px;
}

.filter-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 18px 20px;
}

.filter-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.search-row {
  display: flex;
  gap: 8px;
}

.search-input {
  flex: 1;
  min-width: 0;
}

.search-btns {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.result-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 14px;
  color: var(--color-text-sub);
}

.result-meta strong {
  color: var(--color-text);
  font-variant-numeric: tabular-nums;
}

.concept-filter-tag {
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 12px;
  font-weight: 700;
}

.empty-title {
  margin: 0 0 12px;
  font-size: 15px;
}

.problem-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.problem-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 20px;
  border: 1px solid var(--color-border);
  border-radius: 16px;
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
  color: inherit;
  transition:
    border-color 0.16s ease,
    box-shadow 0.16s ease,
    transform 0.16s ease;
}

.problem-card:hover {
  border-color: var(--color-primary-border);
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}

.card-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.tag {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 700;
}

.tag-school {
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
}

.tag-category {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.tag-type {
  background: var(--color-bg);
  color: var(--color-text-sub);
  border: 1px solid var(--color-border);
}

.diff-easy {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.diff-mid {
  background: var(--color-warn-bg);
  color: var(--color-warn);
}

.diff-hard {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.card-concept {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-ai);
}

.card-preview {
  flex: 1;
  font-size: 14.5px;
  color: var(--color-text);
  line-height: 1.65;
  overflow-x: auto;
}

.card-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding-top: 12px;
  border-top: 1px solid var(--color-border);
  font-size: 12.5px;
}

.code {
  color: var(--color-text-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.go-solve {
  font-weight: 700;
  color: var(--color-primary);
  white-space: nowrap;
}

@media (max-width: 820px) {
  .filter-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .problem-grid {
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

  .filter-card {
    padding: 16px;
  }

  .search-row {
    flex-direction: column;
  }

  .search-btns {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }

  .problem-card {
    padding: 16px;
  }
}
</style>
