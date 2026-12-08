<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getProblemFilters, getProblems } from '@/api/problem'
import AppPagination from '@/components/common/AppPagination.vue'
import MathContent from '@/components/common/MathContent.vue'
import { getErrorMessage } from '@/utils/error'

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
  if (!raw) return ''
  const plain = raw
    .replace(/<style[\s\S]*?<\/style>/gi, ' ')
    .replace(/```html[\s\S]*?```/gi, ' [표 포함] ')
    .replace(/<table[\s\S]*?<\/table>/gi, ' [표 포함] ')
    .replace(/<[^>]+>/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
  return plain.length > 130 ? `${plain.slice(0, 130)}…` : plain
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
        <h1 class="page-title">수학 문제은행</h1>
        <p class="page-sub">
          중·고·대학 2,010문항 · 풀고 틀리면 선수 개념 역추적과 손글씨 AI 첨삭까지 한 번에 연결돼요.
        </p>
      </div>
      <div class="head-actions">
        <RouterLink :to="{ name: 'diagnostic' }" class="btn btn-primary">
          3분 개념 진단 시작
        </RouterLink>
        <RouterLink :to="{ name: 'trails' }" class="btn btn-secondary">
          단계별 개념 트레일
        </RouterLink>
      </div>
    </div>

    <form class="filter-card" @submit.prevent="pushQuery(0)">
      <div class="filter-row">
        <select v-model="filters.school" class="input select" @change="pushQuery(0)">
          <option value="">전체 학교급</option>
          <option v-for="s in filterOptions.schools" :key="s" :value="s">{{ s }}</option>
        </select>

        <select v-model="filters.category" class="input select" @change="pushQuery(0)">
          <option value="">전체 영역</option>
          <option v-for="c in filterOptions.categories" :key="c" :value="c">{{ c }}</option>
        </select>

        <select v-model="filters.difficulty" class="input select" @change="pushQuery(0)">
          <option value="">전체 난이도</option>
          <option v-for="d in filterOptions.difficulties" :key="d" :value="d">난이도 {{ d }}</option>
        </select>

        <select v-model="filters.problemType" class="input select" @change="pushQuery(0)">
          <option value="">전체 유형</option>
          <option v-for="t in filterOptions.problemTypes" :key="t" :value="t">{{ t }}</option>
        </select>
      </div>

      <div class="search-row">
        <input v-model="filters.keyword" type="text" class="input search-input"
          placeholder="개념명, 성취기준, 문제 키워드로 검색하세요 (예: 도수분포표, 미분, 이차방정식)" />
        <button type="submit" class="btn btn-primary">검색</button>
        <button type="button" class="btn btn-secondary" @click="resetFilters">초기화</button>
      </div>
    </form>

    <div class="result-meta">
      <span>총 <strong>{{ totalElements.toLocaleString() }}</strong>문항</span>
      <span v-if="route.query.conceptId" class="concept-filter-tag">
        개념 ID #{{ route.query.conceptId }} 필터 적용 중
      </span>
    </div>

    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>
    <p v-else-if="loading" class="state-box">문제를 불러오는 중…</p>
    <p v-else-if="problems.length === 0" class="state-box">조건에 맞는 문제가 없습니다.</p>

    <div v-else class="problem-grid">
      <RouterLink v-for="item in problems" :key="item.problemId"
        :to="{ name: 'problem-solve', params: { problemId: item.problemId } }" class="problem-card">
        <div class="card-tags">
          <span class="tag tag-school">{{ item.school }} {{ item.grade }}</span>
          <span class="tag tag-category">{{ item.category }}</span>
          <span class="tag" :class="diffClass(item.difficulty)">{{ item.difficulty }}</span>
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
  color: var(--color-text-sub);
  font-size: 14px;
}

.head-actions {
  display: flex;
  gap: 8px;
}

.filter-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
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
}

.result-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 14px;
  color: var(--color-text-sub);
}

.concept-filter-tag {
  padding: 2px 10px;
  border-radius: 999px;
  background: #e7f5ff;
  color: #1971c2;
  font-size: 12px;
  font-weight: 600;
}

.state-box {
  padding: 48px 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  text-align: center;
  color: var(--color-text-sub);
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
  padding: 18px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  color: inherit;
  text-decoration: none;
  transition: border-color 0.15s ease, transform 0.15s ease;
}

.problem-card:hover {
  border-color: var(--color-primary);
  transform: translateY(-2px);
}

.card-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.tag {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
}

.tag-school {
  background: #f1f3f5;
  color: #495057;
}

.tag-category {
  background: #e7f5ff;
  color: #1971c2;
}

.tag-type {
  background: #f8f9fa;
  color: var(--color-text-sub);
  border: 1px solid var(--color-border);
}

.diff-easy {
  background: #ebfbee;
  color: #2b8a3e;
}

.diff-mid {
  background: #fff4e6;
  color: #d9480f;
}

.diff-hard {
  background: #fff5f5;
  color: #c92a2a;
}

.card-concept {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-primary);
}

.card-preview {
  flex: 1;
  font-size: 14px;
  color: var(--color-text);
  line-height: 1.6;
}

.card-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 10px;
  border-top: 1px solid var(--color-border);
  font-size: 12px;
}

.code {
  color: var(--color-text-sub);
}

.go-solve {
  font-weight: 700;
  color: var(--color-primary);
}

@media (max-width: 768px) {
  .filter-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .problem-grid {
    grid-template-columns: 1fr;
  }
}
</style>
