<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import {
  getAdminProblem,
  getAdminProblems,
  getProblemQuality,
  getProblemReports,
  handleProblemReport,
  setProblemActive,
} from '@/api/admin'
import { getProblemFilters } from '@/api/problem'
import AdminConfirmModal from '@/components/admin/AdminConfirmModal.vue'
import AdminDetailDrawer from '@/components/admin/AdminDetailDrawer.vue'
import AdminFilterBar from '@/components/admin/AdminFilterBar.vue'
import AdminProblemPreview from '@/components/admin/AdminProblemPreview.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import MathContent from '@/components/common/MathContent.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { labelOf } from '@/constants/admin'
import { REPORT_STATUSES } from '@/constants/report'
import { useToastStore } from '@/stores/toast'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/**
 * 문제 관리. tab 쿼리로 세 화면을 바꾼다: 문제 목록(기본) · 오류 신고(reports) · 품질 지표(quality).
 * 어느 탭에서든 문제를 누르면 오른쪽 상세 패널(detail=문제 ID)에서 미리보기 · 활성 전환 · 오류 신고 처리를 하고,
 * 내용 수정은 별도 화면(admin-problem-edit)에서 한다.
 */
const PAGE_SIZE = 20
const TABS = [
  { value: 'list', label: '문제 목록' },
  { value: 'reports', label: '오류 신고' },
  { value: 'quality', label: '품질 지표' },
]

const toast = useToastStore()
const { page, detailId, pick, digits, route, updateQuery, changePage, openDetail, closeDetail } =
  useAdminQuery()

const tab = computed(() => pick('tab', ['reports', 'quality']) ?? 'list')

function setTab(value) {
  // 탭마다 쓰는 쿼리가 다르므로 detail 만 남기고 비운다.
  updateQuery({
    tab: value === 'list' ? undefined : value,
    page: undefined,
    school: undefined,
    category: undefined,
    difficulty: undefined,
    problemType: undefined,
    active: undefined,
    reported: undefined,
    keyword: undefined,
    status: undefined,
  })
}

/* ───── 필터 옵션 (문제 은행 필터 API 재사용) ───── */
const filterOptions = ref({ schools: [], categories: [], difficulties: [], problemTypes: [] })
onMounted(async () => {
  try {
    const { data } = await getProblemFilters()
    filterOptions.value = data
  } catch {
    // 필터 옵션을 못 받아도 목록은 볼 수 있다.
  }
})
const asOptions = (values) => (values ?? []).map((value) => ({ value, label: value }))

const LIST_SELECTS = computed(() => [
  { key: 'school', label: '학교급', options: asOptions(filterOptions.value.schools) },
  { key: 'category', label: '영역', options: asOptions(filterOptions.value.categories) },
  { key: 'difficulty', label: '난이도', options: asOptions(filterOptions.value.difficulties) },
  { key: 'problemType', label: '유형', options: asOptions(filterOptions.value.problemTypes) },
  {
    key: 'active',
    label: '상태',
    options: [
      { value: 'true', label: '활성' },
      { value: 'false', label: '비활성' },
    ],
  },
  { key: 'reported', label: '오류 신고', options: [{ value: 'true', label: '처리 중 신고 있음' }] },
])

const PROBLEM_COLUMNS = [
  { key: 'problemId', label: 'ID', width: '72px', nowrap: true },
  { key: 'problem', label: '문제' },
  { key: 'difficulty', label: '난이도', nowrap: true },
  { key: 'attemptCount', label: '제출', align: 'right', nowrap: true },
  { key: 'correctRate', label: '정답률', align: 'right', nowrap: true },
  { key: 'pendingReportCount', label: '처리 중 신고', align: 'right', nowrap: true },
  { key: 'active', label: '상태', nowrap: true },
]

const REPORT_COLUMNS = [
  { key: 'problemReportId', label: 'ID', width: '72px', nowrap: true },
  { key: 'problem', label: '문제', nowrap: true },
  { key: 'reason', label: '신고 내용' },
  { key: 'reporter', label: '신고자', nowrap: true },
  { key: 'createdAt', label: '신고일', nowrap: true },
  { key: 'status', label: '상태', nowrap: true },
]

/* ───── 목록 (탭별) ───── */
const listFilters = computed(() => ({
  school: pick('school'),
  category: pick('category'),
  difficulty: pick('difficulty', ['하', '중', '상']),
  problemType: pick('problemType', ['객관식', '주관식']),
  active: pick('active', ['true', 'false']),
  reported: pick('reported', ['true']),
  keyword: pick('keyword'),
  page: page.value,
}))

// 오류 신고 탭: status 가 없으면 대기 중만, RESOLVED · REJECTED 면 그 상태만
const reportStatus = computed(() => pick('status', ['RESOLVED', 'REJECTED']) ?? 'PENDING')
function setReportStatus(value) {
  updateQuery({ status: value === 'PENDING' ? undefined : value, page: undefined })
}
const reportFilters = computed(() => ({
  status: reportStatus.value,
  problemId: digits(route.query.problemId) ?? undefined,
  page: page.value,
}))

const result = ref(null)
const quality = ref(null)
const loading = ref(true)
const errorMessage = ref('')

const query = computed(() => ({
  tab: tab.value,
  params:
    tab.value === 'list' ? listFilters.value : tab.value === 'reports' ? reportFilters.value : {},
}))

async function load() {
  const current = tab.value
  loading.value = true
  errorMessage.value = ''
  try {
    if (current === 'quality') {
      const { data } = await getProblemQuality()
      if (tab.value === current) quality.value = data
    } else {
      const request = current === 'list' ? getAdminProblems : getProblemReports
      const { data } = await request({ ...query.value.params, size: PAGE_SIZE })
      if (tab.value === current) result.value = data
    }
  } catch (error) {
    result.value = null
    quality.value = null
    errorMessage.value = getAdminErrorMessage(error, '목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(
  query,
  (next, prev) => {
    if (prev && next.tab !== prev.tab) result.value = null
    load()
  },
  { immediate: true, deep: true },
)

const rateText = (rate) => (rate === null || rate === undefined ? '-' : `${rate}%`)
const statusTone = (status) =>
  status === 'PENDING' ? 'danger' : status === 'RESOLVED' ? 'success' : 'muted'

/* ───── 상세 패널 ───── */
const detail = ref(null)
const detailReports = ref([])
const detailLoading = ref(false)
const detailError = ref('')

async function loadDetail(id) {
  detailLoading.value = true
  detailError.value = ''
  try {
    const [{ data: problem }, { data: reports }] = await Promise.all([
      getAdminProblem(id),
      getProblemReports({ problemId: id, size: 50 }),
    ])
    if (detailId.value === id) {
      detail.value = problem
      detailReports.value = reports.content
    }
  } catch (error) {
    detail.value = null
    detailError.value = getAdminErrorMessage(error, '문제를 불러오지 못했어요.')
  } finally {
    detailLoading.value = false
  }
}

watch(
  detailId,
  (id) => {
    detail.value = null
    detailReports.value = []
    if (id !== null) loadDetail(id)
  },
  { immediate: true },
)

const drawerOpen = computed({
  get: () => detailId.value !== null,
  set: (value) => {
    if (!value) closeDetail()
  },
})

const correctRate = computed(() => {
  if (!detail.value || detail.value.attemptCount === 0) return null
  return Math.round((detail.value.correctCount * 1000) / detail.value.attemptCount) / 10
})

/* ───── 조치 ───── */
const busy = ref(false)

async function run(action, successMessage, fallback) {
  busy.value = true
  try {
    await action()
    toast.success(successMessage)
    await Promise.all([detailId.value !== null ? loadDetail(detailId.value) : null, load()])
    return true
  } catch (error) {
    toast.error(getAdminErrorMessage(error, fallback))
    return false
  } finally {
    busy.value = false
  }
}

// 비활성화만 확인한다 (출제에서 빠지는 영향이 크다). 다시 활성화는 바로 처리한다.
const deactivateOpen = ref(false)

function toggleActive() {
  if (detail.value.active) {
    deactivateOpen.value = true
    return
  }
  run(
    () => setProblemActive(detail.value.problemId, true),
    '문제를 다시 활성화했어요.',
    '상태를 바꾸지 못했어요.',
  )
}

async function confirmDeactivate() {
  const ok = await run(
    () => setProblemActive(detail.value.problemId, false),
    '문제를 비활성화했어요. 문제 은행 · 추천 · 진단에서 빠져요.',
    '상태를 바꾸지 못했어요.',
  )
  if (ok) deactivateOpen.value = false
}

const handleReport = (report, status) =>
  run(
    () => handleProblemReport(report.problemReportId, status),
    status === 'RESOLVED' ? '오류 신고를 처리 완료했어요.' : '오류 신고를 반려했어요.',
    '오류 신고를 처리하지 못했어요.',
  )

const pendingReports = computed(() => detailReports.value.filter((r) => r.status === 'PENDING'))
const handledReports = computed(() => detailReports.value.filter((r) => r.status !== 'PENDING'))
</script>

<template>
  <section class="admin-list-page">
    <div class="tabs" role="tablist" aria-label="문제 관리">
      <button
        v-for="item in TABS"
        :key="item.value"
        type="button"
        role="tab"
        class="tab"
        :class="{ active: tab === item.value }"
        :aria-selected="tab === item.value"
        @click="setTab(item.value)"
      >
        {{ item.label }}
      </button>
    </div>

    <!-- 문제 목록 -->
    <template v-if="tab === 'list'">
      <AdminFilterBar :selects="LIST_SELECTS" placeholder="문제 코드 · 본문 검색" />
      <p class="total">
        {{ result ? `총 ${result.totalElements.toLocaleString()}문제 · 비활성 포함, 번호순` : '' }}
      </p>
      <AdminTable
        :columns="PROBLEM_COLUMNS"
        :rows="result?.content ?? []"
        row-key="problemId"
        :loading="loading"
        :error="errorMessage"
        empty-text="조건에 맞는 문제가 없어요."
        :selected-key="detailId"
        :row-class="(row) => ({ 'is-hidden': !row.active })"
        @row-click="(row) => openDetail(row.problemId)"
        @retry="load"
      >
        <template #cell-problem="{ row }">
          <span class="problem-cell">
            <span class="code">{{ row.problemCode }}</span>
            <span class="sub">
              {{ row.school }} {{ row.grade }} · {{ row.category }} · {{ row.problemType }}
            </span>
          </span>
        </template>
        <template #cell-attemptCount="{ row }">{{ row.attemptCount.toLocaleString() }}</template>
        <template #cell-correctRate="{ row }">{{ rateText(row.correctRate) }}</template>
        <template #cell-pendingReportCount="{ row }">
          <strong v-if="row.pendingReportCount > 0" class="danger-text">
            {{ row.pendingReportCount }}
          </strong>
          <span v-else class="muted">0</span>
        </template>
        <template #cell-active="{ row }">
          <AdminStatusBadge
            :label="row.active ? '활성' : '비활성'"
            :tone="row.active ? 'success' : 'muted'"
          />
        </template>
      </AdminTable>
      <AppPagination
        v-if="result"
        :page="result.page"
        :total-pages="result.totalPages"
        @change="changePage"
      />
    </template>

    <!-- 오류 신고 -->
    <template v-else-if="tab === 'reports'">
      <div class="status-chips" role="group" aria-label="처리 상태">
        <button
          v-for="item in REPORT_STATUSES"
          :key="item.value"
          type="button"
          class="status-chip"
          :class="{ active: reportStatus === item.value }"
          :aria-pressed="reportStatus === item.value"
          @click="setReportStatus(item.value)"
        >
          {{ item.label }}
        </button>
      </div>
      <p class="total">
        <template v-if="result">
          {{ reportStatus === 'PENDING' ? '대기 중' : labelOf(REPORT_STATUSES, reportStatus) }}
          {{ result.totalElements.toLocaleString() }}건
          {{ reportStatus === 'PENDING' ? '· 먼저 들어온 순' : '· 최신순' }}
        </template>
      </p>
      <AdminTable
        :columns="REPORT_COLUMNS"
        :rows="result?.content ?? []"
        row-key="problemReportId"
        :loading="loading"
        :error="errorMessage"
        :empty-text="
          reportStatus === 'PENDING' ? '처리할 오류 신고가 없어요.' : '조건에 맞는 신고가 없어요.'
        "
        :selected-key="null"
        @row-click="(row) => openDetail(row.problemId)"
        @retry="load"
      >
        <template #cell-problem="{ row }">
          <span class="problem-cell">
            <span class="code">#{{ row.problemId }}</span>
            <span class="sub">
              {{ row.problemCode }}
              <AdminStatusBadge v-if="!row.problemActive" label="비활성" tone="muted" />
            </span>
          </span>
        </template>
        <template #cell-reason="{ row }">
          <span class="reason-text">{{ row.reason }}</span>
        </template>
        <template #cell-reporter="{ row }">{{ row.reporter.nickname }}</template>
        <template #cell-createdAt="{ row }">
          <span class="date">{{ formatDateTime(row.createdAt) }}</span>
        </template>
        <template #cell-status="{ row }">
          <AdminStatusBadge
            :label="labelOf(REPORT_STATUSES, row.status)"
            :tone="statusTone(row.status)"
          />
        </template>
      </AdminTable>
      <AppPagination
        v-if="result"
        :page="result.page"
        :total-pages="result.totalPages"
        @change="changePage"
      />
    </template>

    <!-- 품질 지표 -->
    <template v-else>
      <div v-if="loading && !quality" class="drawer-state">불러오는 중…</div>
      <div v-else-if="errorMessage" class="drawer-state">
        <p>{{ errorMessage }}</p>
        <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
      </div>
      <template v-else-if="quality">
        <section class="quality-section">
          <h3 class="section-title">정답률이 매우 낮은 문제</h3>
          <p class="section-desc">
            제출 {{ quality.minAttempts }}회 이상이면서 정답률 {{ quality.maxCorrectRate }}%
            미만이에요. 정답 · 보기가 틀렸을 수 있어요.
          </p>
          <AdminTable
            :columns="PROBLEM_COLUMNS"
            :rows="quality.lowAccuracy"
            row-key="problemId"
            empty-text="해당하는 문제가 없어요."
            :selected-key="detailId"
            @row-click="(row) => openDetail(row.problemId)"
          >
            <template #cell-problem="{ row }">
              <span class="problem-cell">
                <span class="code">{{ row.problemCode }}</span>
                <span class="sub">{{ row.school }} {{ row.grade }} · {{ row.category }}</span>
              </span>
            </template>
            <template #cell-attemptCount="{ row }">{{
              row.attemptCount.toLocaleString()
            }}</template>
            <template #cell-correctRate="{ row }">
              <strong class="danger-text">{{ rateText(row.correctRate) }}</strong>
            </template>
            <template #cell-active="{ row }">
              <AdminStatusBadge
                :label="row.active ? '활성' : '비활성'"
                :tone="row.active ? 'success' : 'muted'"
              />
            </template>
          </AdminTable>
        </section>

        <section class="quality-section">
          <h3 class="section-title">오류 신고가 많은 문제</h3>
          <p class="section-desc">처리한 신고까지 모두 센 순서예요. (최대 20개)</p>
          <AdminTable
            :columns="[
              ...PROBLEM_COLUMNS.slice(0, 5),
              { key: 'reportCount', label: '전체 신고', align: 'right', nowrap: true },
              ...PROBLEM_COLUMNS.slice(5),
            ]"
            :rows="quality.mostReported"
            row-key="problemId"
            empty-text="오류 신고가 들어온 문제가 없어요."
            :selected-key="detailId"
            @row-click="(row) => openDetail(row.problemId)"
          >
            <template #cell-problem="{ row }">
              <span class="problem-cell">
                <span class="code">{{ row.problemCode }}</span>
                <span class="sub">{{ row.school }} {{ row.grade }} · {{ row.category }}</span>
              </span>
            </template>
            <template #cell-attemptCount="{ row }">{{
              row.attemptCount.toLocaleString()
            }}</template>
            <template #cell-correctRate="{ row }">{{ rateText(row.correctRate) }}</template>
            <template #cell-reportCount="{ row }">
              <strong>{{ row.reportCount }}</strong>
            </template>
            <template #cell-pendingReportCount="{ row }">
              <strong v-if="row.pendingReportCount > 0" class="danger-text">
                {{ row.pendingReportCount }}
              </strong>
              <span v-else class="muted">0</span>
            </template>
            <template #cell-active="{ row }">
              <AdminStatusBadge
                :label="row.active ? '활성' : '비활성'"
                :tone="row.active ? 'success' : 'muted'"
              />
            </template>
          </AdminTable>
        </section>
      </template>
    </template>

    <AdminDetailDrawer v-model:open="drawerOpen" title="문제 상세">
      <div v-if="detailLoading && !detail" class="drawer-state">불러오는 중…</div>
      <div v-else-if="detailError" class="drawer-state">
        <p>{{ detailError }}</p>
        <button type="button" class="btn btn-secondary" @click="loadDetail(detailId)">
          다시 시도
        </button>
      </div>
      <template v-else-if="detail">
        <div class="badges">
          <AdminStatusBadge
            :label="detail.active ? '활성' : '비활성'"
            :tone="detail.active ? 'success' : 'muted'"
          />
          <AdminStatusBadge :label="detail.problemType" tone="primary" />
          <AdminStatusBadge :label="`난이도 ${detail.difficulty}`" tone="muted" />
          <AdminStatusBadge
            v-if="detail.pendingReportCount > 0"
            :label="`오류 신고 ${detail.pendingReportCount}건`"
            tone="danger"
          />
        </div>
        <h3 class="problem-title">#{{ detail.problemId }} · {{ detail.problemCode }}</h3>
        <p class="meta">
          {{ detail.school }} {{ detail.grade }} {{ detail.semester }} · {{ detail.category }} ·
          <MathContent :content="detail.conceptName" inline />
        </p>
        <dl class="stats">
          <div>
            <dt>제출</dt>
            <dd>{{ detail.attemptCount.toLocaleString() }}회</dd>
          </div>
          <div>
            <dt>정답</dt>
            <dd>{{ detail.correctCount.toLocaleString() }}회</dd>
          </div>
          <div>
            <dt>정답률</dt>
            <dd>{{ rateText(correctRate) }}</dd>
          </div>
        </dl>
        <p v-if="!detail.active" class="alert alert-info note">
          비활성 문제예요. 문제 은행 목록 · 추천 · 진단 · 산책로에 나오지 않고, 이미 연결된 글 ·
          학습 기록 · 오답노트에서는 그대로 보여요.
        </p>

        <section v-if="detailReports.length > 0" class="reports" aria-label="오류 신고">
          <h4>오류 신고 {{ detailReports.length }}건</h4>
          <ul class="report-list">
            <li v-for="report in pendingReports" :key="report.problemReportId" class="report">
              <div class="report-head">
                <strong>{{ report.reporter.nickname }}</strong>
                <span class="date">{{ formatDateTime(report.createdAt) }}</span>
                <AdminStatusBadge class="report-status" label="대기" tone="danger" />
              </div>
              <p class="report-reason">{{ report.reason }}</p>
              <div class="report-actions">
                <button
                  type="button"
                  class="btn btn-secondary btn-xs"
                  :disabled="busy"
                  @click="handleReport(report, 'REJECTED')"
                >
                  반려
                </button>
                <button
                  type="button"
                  class="btn btn-primary btn-xs"
                  :disabled="busy"
                  @click="handleReport(report, 'RESOLVED')"
                >
                  처리 완료
                </button>
              </div>
            </li>
            <li
              v-for="report in handledReports"
              :key="report.problemReportId"
              class="report handled"
            >
              <div class="report-head">
                <strong>{{ report.reporter.nickname }}</strong>
                <span class="date">{{ formatDateTime(report.createdAt) }}</span>
                <AdminStatusBadge
                  class="report-status"
                  :label="labelOf(REPORT_STATUSES, report.status)"
                  :tone="statusTone(report.status)"
                />
              </div>
              <p class="report-reason">{{ report.reason }}</p>
              <p class="handled-by">
                {{ report.handledByNickname ?? '관리자' }} · {{ formatDateTime(report.handledAt) }}
              </p>
            </li>
          </ul>
        </section>

        <AdminProblemPreview
          class="preview"
          :question-text="detail.questionText"
          :choices="detail.choices"
          :answer="detail.answer"
          :solution="detail.solution"
        />
      </template>

      <template v-if="detail" #footer>
        <RouterLink
          v-if="detail.active"
          :to="{ name: 'problem-solve', params: { problemId: detail.problemId } }"
          class="btn btn-secondary footer-left"
          target="_blank"
        >
          풀이 화면에서 보기 ↗
        </RouterLink>
        <button type="button" class="btn btn-secondary" :disabled="busy" @click="toggleActive">
          {{ detail.active ? '비활성화' : '다시 활성화' }}
        </button>
        <RouterLink
          :to="{ name: 'admin-problem-edit', params: { problemId: detail.problemId } }"
          class="btn btn-primary"
        >
          내용 수정
        </RouterLink>
      </template>
    </AdminDetailDrawer>

    <AdminConfirmModal
      v-model:open="deactivateOpen"
      title="문제 비활성화"
      confirm-label="비활성화"
      danger
      :busy="busy"
      @confirm="confirmDeactivate"
    >
      <p class="confirm-text">
        <strong>#{{ detail?.problemId }} {{ detail?.problemCode }}</strong
        ><br />
        문제 은행 목록 · 추천 · 진단 · 산책로에서 빠져요. 이미 이 문제를 푼 기록 · 오답노트 · 글
        태그에서는 그대로 보여요. 언제든 다시 활성화할 수 있어요.
      </p>
    </AdminConfirmModal>
  </section>
</template>

<style scoped>
.admin-list-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-width: 1400px;
}

.status-chips {
  display: flex;
  gap: 6px;
}

.status-chip {
  min-height: 34px;
  padding: 0 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
}

.status-chip:hover {
  border-color: var(--color-border-strong);
}

.status-chip.active {
  border-color: var(--color-primary-border);
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.tabs {
  display: flex;
  gap: 4px;
  border-bottom: 1px solid var(--color-border);
}

.tab {
  padding: 10px 16px;
  border: none;
  border-bottom: 2px solid transparent;
  margin-bottom: -1px;
  background: none;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14.5px;
  font-weight: 600;
  cursor: pointer;
}

.tab:hover {
  color: var(--color-text);
}

.tab.active {
  border-bottom-color: var(--color-primary);
  color: var(--color-primary);
}

.total {
  min-height: 20px;
  margin: 0;
  color: var(--color-text-sub);
  font-size: 13.5px;
  text-align: right;
}

.problem-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.code {
  font-weight: 600;
  overflow-wrap: anywhere;
}

.sub {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text-sub);
  font-size: 12.5px;
}

:deep(.is-hidden) .code {
  color: var(--color-text-muted);
}

.danger-text {
  color: var(--color-danger);
}

.muted {
  color: var(--color-text-muted);
}

.reason-text {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow-wrap: anywhere;
}

.date {
  color: var(--color-text-sub);
  font-size: 13px;
}

.quality-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 12px;
}

.section-title {
  margin: 0;
  font-size: 16px;
}

.section-desc {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 13.5px;
}

.drawer-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 40px 0;
  color: var(--color-text-sub);
  text-align: center;
}

.badges {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}

.problem-title {
  margin: 0 0 4px;
  font-size: 17px;
  overflow-wrap: anywhere;
}

.meta {
  margin: 0 0 12px;
  color: var(--color-text-sub);
  font-size: 13px;
}

.stats {
  display: flex;
  gap: 24px;
  margin: 0 0 12px;
}

.stats dt {
  color: var(--color-text-sub);
  font-size: 12.5px;
}

.stats dd {
  margin: 2px 0 0;
  font-size: 16px;
  font-weight: 700;
}

.note {
  margin: 0 0 12px;
  font-size: 13px;
}

.reports {
  margin-bottom: 20px;
}

.reports h4 {
  margin: 0 0 8px;
  font-size: 14px;
}

.report-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.report {
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.report.handled {
  background: var(--color-surface-subtle);
}

.report-head {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.report-status {
  margin-left: auto;
}

.report-reason {
  margin: 6px 0 0;
  font-size: 14px;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.report-actions {
  display: flex;
  justify-content: flex-end;
  gap: 6px;
  margin-top: 6px;
}

.handled-by {
  margin: 4px 0 0;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.btn-xs {
  min-height: 30px;
  padding: 0 10px;
  font-size: 12.5px;
}

.preview {
  margin-top: 4px;
}

.footer-left {
  margin-right: auto;
}

.confirm-text {
  margin: 0;
}
</style>
