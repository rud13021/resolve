<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { getAdminAuditLogs, getAdminMembers } from '@/api/admin'
import AdminDetailDrawer from '@/components/admin/AdminDetailDrawer.vue'
import AdminFilterBar from '@/components/admin/AdminFilterBar.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import {
  ADMIN_ACTION_TYPES,
  ADMIN_TARGET_TYPES,
  actionOf,
  auditSummary,
  auditTargetLink,
  labelOf,
} from '@/constants/admin'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/**
 * 관리자 활동 로그: 관리자 · 활동 종류 · 대상 종류 · 기간 필터, 최신순. 행을 누르면 오른쪽에 detail(사유 · 변경 요약)을 보여 준다.
 * 로그는 지울 수 없고, 관리자 변경 API 가 같은 트랜잭션으로 남긴다.
 */
const PAGE_SIZE = 20
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/

const { page, detailId, pick, updateQuery, changePage, openDetail, closeDetail } = useAdminQuery()

const admins = ref([])
onMounted(async () => {
  try {
    const { data } = await getAdminMembers({ role: 'ROLE_ADMIN', size: 100 })
    admins.value = data.content
  } catch {
    admins.value = []
  }
})

const SELECTS = computed(() => [
  {
    key: 'adminId',
    label: '관리자',
    options: admins.value.map((a) => ({ value: String(a.memberId), label: a.nickname })),
  },
  { key: 'actionType', label: '활동', options: ADMIN_ACTION_TYPES },
  { key: 'targetType', label: '대상', options: ADMIN_TARGET_TYPES },
])

// 앞 네 칸은 내용만큼만 차지하고, 남는 너비는 모두 내용 칸에 준다
const COLUMNS = [
  { key: 'createdAt', label: '시각', nowrap: true },
  { key: 'admin', label: '관리자' },
  { key: 'actionType', label: '활동', nowrap: true },
  { key: 'target', label: '대상', nowrap: true },
  { key: 'summary', label: '내용', width: '50%' },
]

const datePick = (key) => {
  const value = pick(key)
  return value && DATE_RE.test(value) ? value : undefined
}

const filters = computed(() => ({
  adminId: pick('adminId') && /^\d+$/.test(pick('adminId')) ? Number(pick('adminId')) : undefined,
  actionType: pick(
    'actionType',
    ADMIN_ACTION_TYPES.map((a) => a.value),
  ),
  targetType: pick(
    'targetType',
    ADMIN_TARGET_TYPES.map((t) => t.value),
  ),
  targetId:
    pick('targetId') && /^\d+$/.test(pick('targetId')) ? Number(pick('targetId')) : undefined,
  from: datePick('from'),
  to: datePick('to'),
  page: page.value,
}))

const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getAdminAuditLogs({ ...filters.value, size: PAGE_SIZE })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getAdminErrorMessage(error, '활동 로그를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}
watch(filters, load, { immediate: true, deep: true })

function setDate(key, value) {
  updateQuery({ [key]: value || undefined, page: undefined })
}

const targetLabel = (log) => `${labelOf(ADMIN_TARGET_TYPES, log.targetType)} #${log.targetId}`

/* ───── 상세 패널 (지금 페이지의 행) ───── */
const selected = computed(
  () => result.value?.content.find((log) => log.logId === detailId.value) ?? null,
)
const drawerOpen = computed({
  get: () => selected.value !== null,
  set: (value) => {
    if (!value) closeDetail()
  },
})

const DETAIL_LABELS = {
  reason: '사유',
  previousReason: '이전 정지 사유',
  suspendReason: '정지 사유',
  writerId: '작성자',
  boardId: '글',
  title: '제목',
  problemCode: '문제 코드',
  problemId: '문제',
  changedFields: '바뀐 칸',
  answer: '정답',
  handledCount: '처리한 신고',
  hidden: '대상 숨김',
  restored: '숨김 해제',
  suspended: '작성자 정지',
  targetDeleted: '대상 삭제됨',
  creatorId: '개설자',
  official: '공식 챌린지',
  previousEndDate: '이전 종료일',
  endDate: '종료일',
  inProgress: '진행 중이던 참여자',
  participants: '함께 지운 참여 기록',
  completed: '완주자',
  message: '배너 문구',
  startsAt: '시작',
  endsAt: '종료',
  word: '금칙어',
  previousWord: '이전 금칙어',
}
const FIELD_LABELS = {
  questionText: '본문',
  choices: '보기',
  answer: '정답',
  solution: '해설',
  message: '문구',
  level: '종류',
  startsAt: '시작',
  endsAt: '종료',
}

function detailValue(key, value) {
  if (value === true) return '예'
  if (value === false) return '아니요'
  if (key === 'creatorId') return `회원 #${value}`
  if (key === 'inProgress' || key === 'participants' || key === 'completed') return `${value}명`
  if (key === 'startsAt' || key === 'endsAt') return formatDateTime(value)
  if (key === 'changedFields') return value.map((f) => FIELD_LABELS[f] ?? f).join(', ')
  if (key === 'answer') return `${value.before} → ${value.after}`
  if (key === 'handledCount') return `${value}건`
  if (key === 'writerId') return `회원 #${value}`
  if (key === 'boardId') return `글 #${value}`
  if (key === 'problemId') return `문제 #${value}`
  return String(value)
}

const detailRows = computed(() =>
  Object.entries(selected.value?.detail ?? {}).map(([key, value]) => ({
    key,
    label: DETAIL_LABELS[key] ?? key,
    value: detailValue(key, value),
    link:
      key === 'writerId' || key === 'creatorId'
        ? { name: 'admin-members', query: { detail: value } }
        : key === 'boardId'
          ? { name: 'admin-boards', query: { detail: value } }
          : null,
  })),
)

const totalText = computed(() =>
  result.value ? `총 ${result.value.totalElements.toLocaleString()}건` : '',
)
</script>

<template>
  <section class="admin-list-page">
    <div class="list-head">
      <AdminFilterBar :selects="SELECTS" :show-keyword="false">
        <label class="date-field">
          <span>시작일</span>
          <input
            class="input"
            type="date"
            :value="filters.from ?? ''"
            :max="filters.to"
            @change="setDate('from', $event.target.value)"
          />
        </label>
        <label class="date-field">
          <span>종료일</span>
          <input
            class="input"
            type="date"
            :value="filters.to ?? ''"
            :min="filters.from"
            @change="setDate('to', $event.target.value)"
          />
        </label>
      </AdminFilterBar>
    </div>
    <div class="list-sub">
      <span v-if="filters.targetId" class="target-filter">
        {{ labelOf(ADMIN_TARGET_TYPES, filters.targetType) ?? '대상' }} #{{ filters.targetId }} 만
        보는 중
        <button
          type="button"
          class="btn-link"
          @click="updateQuery({ targetId: undefined, page: undefined })"
        >
          해제
        </button>
      </span>
      <span class="total">{{ totalText }}</span>
    </div>

    <AdminTable
      :columns="COLUMNS"
      :rows="result?.content ?? []"
      row-key="logId"
      :loading="loading"
      :error="errorMessage"
      empty-text="조건에 맞는 활동이 없어요."
      :selected-key="detailId"
      @row-click="(row) => openDetail(row.logId)"
      @retry="load"
    >
      <template #cell-createdAt="{ row }">
        <span class="date">{{ formatDateTime(row.createdAt) }}</span>
      </template>
      <template #cell-admin="{ row }">
        {{ row.adminNickname ?? `관리자 #${row.adminId}` }}
      </template>
      <template #cell-actionType="{ row }">
        <AdminStatusBadge
          :label="actionOf(row.actionType).label"
          :tone="actionOf(row.actionType).tone"
        />
      </template>
      <template #cell-target="{ row }">
        <span class="target">{{ targetLabel(row) }}</span>
      </template>
      <template #cell-summary="{ row }">
        <span class="summary">{{ auditSummary(row) || '–' }}</span>
      </template>
    </AdminTable>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />

    <AdminDetailDrawer v-model:open="drawerOpen" title="활동 상세">
      <template v-if="selected">
        <p class="drawer-head">
          <AdminStatusBadge
            :label="actionOf(selected.actionType).label"
            :tone="actionOf(selected.actionType).tone"
          />
          <span class="date">{{ formatDateTime(selected.createdAt) }}</span>
        </p>
        <dl class="info">
          <dt>관리자</dt>
          <dd>
            <RouterLink :to="{ name: 'admin-members', query: { detail: selected.adminId } }">
              {{ selected.adminNickname ?? '(삭제된 관리자)' }} #{{ selected.adminId }}
            </RouterLink>
          </dd>
          <dt>대상</dt>
          <dd>
            <RouterLink v-if="auditTargetLink(selected)" :to="auditTargetLink(selected)">
              {{ targetLabel(selected) }} →
            </RouterLink>
            <span v-else>{{ targetLabel(selected) }}</span>
          </dd>
          <template v-for="row in detailRows" :key="row.key">
            <dt>{{ row.label }}</dt>
            <dd>
              <RouterLink v-if="row.link" :to="row.link">{{ row.value }}</RouterLink>
              <span v-else>{{ row.value }}</span>
            </dd>
          </template>
        </dl>
        <p class="hint">
          삭제된 글 · 댓글은 링크를 열면 찾을 수 없다고 나와요. 본문 원문은 로그에 남기지 않아요.
        </p>
      </template>
    </AdminDetailDrawer>
  </section>
</template>

<style scoped>
.admin-list-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-width: 1400px;
}

.list-sub {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: -4px;
}

.total {
  margin-left: auto;
  color: var(--color-text-sub);
  font-size: 13.5px;
}

.target-filter {
  color: var(--color-text-sub);
  font-size: 13.5px;
}

.date-field {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text-sub);
  font-size: 13px;
}

.date-field .input {
  width: auto;
  min-height: 40px;
}

.date {
  color: var(--color-text-sub);
}

.target {
  font-variant-numeric: tabular-nums;
}

.summary {
  overflow-wrap: break-word;
}

.drawer-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0 0 16px;
}

.info {
  display: grid;
  grid-template-columns: 110px minmax(0, 1fr);
  gap: 10px 12px;
  margin: 0;
  font-size: 14px;
}

.info dt {
  color: var(--color-text-sub);
}

.info dd {
  margin: 0;
  overflow-wrap: anywhere;
}

.hint {
  margin: 20px 0 0;
  color: var(--color-text-muted);
  font-size: 12.5px;
}
</style>
