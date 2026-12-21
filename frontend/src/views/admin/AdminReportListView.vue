<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { getAdminReport, getAdminReports, handleAdminReport } from '@/api/admin'
import AdminDetailDrawer from '@/components/admin/AdminDetailDrawer.vue'
import AdminFilterBar from '@/components/admin/AdminFilterBar.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import AppModal from '@/components/common/AppModal.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import MathContent from '@/components/common/MathContent.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { SUSPEND_REASON_MAX, labelOf } from '@/constants/admin'
import { REPORT_REASONS, REPORT_STATUSES, REPORT_TARGET_TYPES } from '@/constants/report'
import { useToastStore } from '@/stores/toast'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/**
 * 신고 처리: 같은 대상(글 · 댓글)의 신고를 묶은 큐. 오른쪽 상세 패널에서 원문과 신고 목록을 보고
 * 승인(숨김 · 작성자 정지 선택) 또는 반려(숨겨진 대상 복구 선택)한다. 같은 대상의 대기 중 신고는 한꺼번에 처리된다.
 * 상태는 status 쿼리(기본 대기), 열린 상세는 detail=BOARD-12 처럼 쿼리에 둔다.
 */
const PAGE_SIZE = 20
const STATUS_VALUES = REPORT_STATUSES.map((s) => s.value)

const toast = useToastStore()
const { page, pick, route, updateQuery, changePage } = useAdminQuery()

const SELECTS = [{ key: 'targetType', label: '대상', options: REPORT_TARGET_TYPES }]

const status = computed(() => pick('status', STATUS_VALUES) ?? 'PENDING')

const COLUMNS = computed(() => [
  { key: 'target', label: '신고 대상' },
  { key: 'writer', label: '작성자', nowrap: true },
  {
    key: 'reportCount',
    label: status.value === 'PENDING' ? '대기 신고' : '신고',
    align: 'right',
    nowrap: true,
  },
  { key: 'reasonTypes', label: '사유' },
  {
    key: 'time',
    label: status.value === 'PENDING' ? '최근 신고' : '처리',
    nowrap: true,
  },
  { key: 'state', label: '대상 상태', nowrap: true },
])

const filters = computed(() => ({
  status: status.value,
  targetType: pick(
    'targetType',
    REPORT_TARGET_TYPES.map((t) => t.value),
  ),
  page: page.value,
}))

const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getAdminReports({ ...filters.value, size: PAGE_SIZE })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getAdminErrorMessage(error, '신고 목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(filters, load, { immediate: true, deep: true })

function setStatus(value) {
  updateQuery({ status: value === 'PENDING' ? undefined : value, page: undefined })
}

const reasonLabel = (value) => labelOf(REPORT_REASONS, value)
const targetLabel = (value) => labelOf(REPORT_TARGET_TYPES, value)
const keyOf = (row) => `${row.targetType}-${row.targetId}`
// 테이블 행 키 · 선택 강조용으로 "BOARD-12" 같은 key 를 붙인다.
const rows = computed(() =>
  (result.value?.content ?? []).map((row) => ({ ...row, key: keyOf(row) })),
)

/* ───── 상세 패널 ───── */
const detailKey = computed(() => {
  const value = route.query.detail
  const match = typeof value === 'string' ? /^(BOARD|COMMENT)-(\d+)$/.exec(value) : null
  return match ? { targetType: match[1], targetId: Number(match[2]), key: value } : null
})

const detail = ref(null)
const detailLoading = ref(false)
const detailError = ref('')

async function loadDetail() {
  const current = detailKey.value
  if (!current) return
  detailLoading.value = true
  detailError.value = ''
  try {
    const { data } = await getAdminReport(current.targetType, current.targetId)
    if (detailKey.value?.key === current.key) detail.value = data
  } catch (error) {
    detail.value = null
    detailError.value = getAdminErrorMessage(error, '신고 내용을 불러오지 못했어요.')
  } finally {
    detailLoading.value = false
  }
}

watch(
  () => detailKey.value?.key,
  () => {
    detail.value = null
    if (detailKey.value) loadDetail()
  },
  { immediate: true },
)

const openDetail = (row) => updateQuery({ detail: keyOf(row) }, { replace: true })
const drawerOpen = computed({
  get: () => detailKey.value !== null,
  set: (value) => {
    if (!value) updateQuery({ detail: undefined }, { replace: true })
  },
})

/** 원문 보러 가기: 숨긴 글 · 숨긴 글의 댓글은 일반 화면에서 안 보이므로 관리자 커뮤니티 화면으로 보낸다. */
const boardLink = computed(() => {
  if (!detail.value?.boardId) return null
  return { name: 'admin-boards', query: { detail: detail.value.boardId } }
})

/* ───── 처리 모달 ───── */
const handleAction = ref(null) // 'RESOLVE' | 'REJECT' | null
const handleOpen = computed({
  get: () => handleAction.value !== null,
  set: (value) => {
    if (!value && !busy.value) handleAction.value = null
  },
})
const hideTarget = ref(true)
const suspendWriter = ref(false)
const suspendReason = ref('')
const restoreTarget = ref(false)
const touched = ref(false)
const busy = ref(false)

function openHandle(action) {
  handleAction.value = action
  hideTarget.value = !detail.value.targetHidden && !detail.value.targetDeleted
  suspendWriter.value = false
  suspendReason.value = ''
  restoreTarget.value = detail.value.targetHidden
  touched.value = false
}

const canSuspend = computed(
  () => !!detail.value && !detail.value.targetDeleted && !detail.value.writer?.withdrawn,
)
const reasonError = computed(() => {
  if (!suspendWriter.value) return ''
  const trimmed = suspendReason.value.trim()
  if (!trimmed) return '정지 사유를 입력해 주세요.'
  if (trimmed.length > SUSPEND_REASON_MAX)
    return `정지 사유는 ${SUSPEND_REASON_MAX}자 이하로 입력해 주세요.`
  return ''
})

async function submitHandle() {
  touched.value = true
  if (reasonError.value || busy.value) return
  const resolve = handleAction.value === 'RESOLVE'
  const { targetType, targetId } = detail.value
  busy.value = true
  try {
    const { data } = await handleAdminReport(targetType, targetId, {
      action: handleAction.value,
      hideTarget: resolve && hideTarget.value,
      suspendWriter: resolve && suspendWriter.value,
      suspendReason: resolve && suspendWriter.value ? suspendReason.value.trim() : undefined,
      restoreTarget: !resolve && restoreTarget.value,
    })
    const parts = [`신고 ${data.handledCount}건을 ${resolve ? '처리' : '반려'}했어요.`]
    if (resolve && hideTarget.value && data.targetHidden) parts.push('대상을 숨겼어요.')
    if (data.writerSuspended) parts.push('작성자를 정지했어요.')
    if (!resolve && restoreTarget.value && !data.targetHidden) parts.push('대상을 다시 공개했어요.')
    toast.success(parts.join(' '))
    handleAction.value = null
    await Promise.all([loadDetail(), load()])
  } catch (error) {
    toast.error(getAdminErrorMessage(error, '신고를 처리하지 못했어요.'))
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section class="admin-list-page">
    <div class="status-tabs" role="tablist" aria-label="신고 상태">
      <button
        v-for="item in REPORT_STATUSES"
        :key="item.value"
        type="button"
        role="tab"
        class="status-tab"
        :class="{ active: status === item.value }"
        :aria-selected="status === item.value"
        @click="setStatus(item.value)"
      >
        {{ item.label }}
      </button>
    </div>

    <div class="list-head">
      <AdminFilterBar :selects="SELECTS" :show-keyword="false" />
    </div>
    <p class="total">
      <template v-if="result">
        대상 {{ result.totalElements.toLocaleString() }}개
        <template v-if="status === 'PENDING'"> · 신고 많은 순</template>
        <template v-else> · 최근 처리순</template>
      </template>
    </p>

    <AdminTable
      :columns="COLUMNS"
      :rows="rows"
      row-key="key"
      :loading="loading"
      :error="errorMessage"
      :empty-text="status === 'PENDING' ? '처리할 신고가 없어요.' : '조건에 맞는 신고가 없어요.'"
      :selected-key="detailKey?.key ?? null"
      :row-class="(row) => ({ 'is-hidden': row.targetHidden || row.targetDeleted })"
      @row-click="openDetail"
      @retry="load"
    >
      <template #cell-target="{ row }">
        <span class="target-cell">
          <AdminStatusBadge
            :label="targetLabel(row.targetType)"
            :tone="row.targetType === 'BOARD' ? 'primary' : 'muted'"
          />
          <span v-if="row.targetDeleted" class="preview deleted">삭제된 대상이에요.</span>
          <span v-else class="target-text">
            <span v-if="row.targetType === 'COMMENT'" class="board-title">
              {{ row.boardTitle }}
            </span>
            <span class="preview">
              {{ row.targetType === 'BOARD' ? row.boardTitle : row.preview }}
            </span>
          </span>
        </span>
      </template>
      <template #cell-writer="{ row }">{{ row.writer?.nickname ?? '-' }}</template>
      <template #cell-reportCount="{ row }">
        <strong class="count" :class="{ many: status === 'PENDING' && row.reportCount >= 3 }">
          {{ row.reportCount.toLocaleString() }}
        </strong>
      </template>
      <template #cell-reasonTypes="{ row }">
        <span class="reasons">
          <span v-for="reason in row.reasonTypes" :key="reason" class="reason-chip">
            {{ reasonLabel(reason) }}
          </span>
        </span>
      </template>
      <template #cell-time="{ row }">
        <span class="date">
          {{ formatDateTime(status === 'PENDING' ? row.lastReportedAt : row.handledAt) }}
        </span>
      </template>
      <template #cell-state="{ row }">
        <AdminStatusBadge v-if="row.targetDeleted" label="삭제됨" tone="muted" />
        <AdminStatusBadge v-else-if="row.targetHidden" label="숨김" tone="warn" />
        <AdminStatusBadge v-else label="공개" tone="success" />
      </template>
    </AdminTable>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />

    <AdminDetailDrawer v-model:open="drawerOpen" title="신고 상세">
      <div v-if="detailLoading && !detail" class="drawer-state">불러오는 중…</div>
      <div v-else-if="detailError" class="drawer-state">
        <p>{{ detailError }}</p>
        <button type="button" class="btn btn-secondary" @click="loadDetail">다시 시도</button>
      </div>
      <template v-else-if="detail">
        <div class="badges">
          <AdminStatusBadge
            :label="targetLabel(detail.targetType)"
            :tone="detail.targetType === 'BOARD' ? 'primary' : 'muted'"
          />
          <AdminStatusBadge v-if="detail.targetDeleted" label="삭제됨" tone="muted" />
          <AdminStatusBadge v-else-if="detail.targetHidden" label="숨김" tone="warn" />
          <AdminStatusBadge v-else label="공개" tone="success" />
          <AdminStatusBadge
            v-if="detail.pendingCount > 0"
            :label="`대기 ${detail.pendingCount}건`"
            tone="danger"
          />
        </div>

        <template v-if="detail.targetDeleted">
          <p class="alert alert-info note">
            작성자가 지웠거나 관리자가 삭제한 대상이에요. 숨김 · 정지 없이 처리 상태만 바꿀 수
            있어요.
          </p>
        </template>
        <template v-else>
          <h3 class="target-title">
            {{
              detail.targetType === 'COMMENT' ? `댓글 · ${detail.boardTitle}` : detail.boardTitle
            }}
          </h3>
          <p class="meta">
            작성자
            <RouterLink
              v-if="!detail.writer.withdrawn"
              :to="{ name: 'admin-members', query: { detail: detail.writer.memberId } }"
              class="text-link"
            >
              {{ detail.writer.nickname }}
            </RouterLink>
            <span v-else>{{ detail.writer.nickname }}</span>
            <template v-if="boardLink">
              ·
              <RouterLink :to="boardLink" class="text-link">커뮤니티 관리에서 보기</RouterLink>
            </template>
          </p>
          <p
            v-if="detail.targetType === 'COMMENT' && detail.boardHidden && !detail.targetHidden"
            class="alert alert-info note"
          >
            이 댓글이 달린 글이 숨겨져 있어 일반 화면에서는 댓글도 보이지 않아요.
          </p>
          <div class="target-body">
            <MathContent :content="detail.content" images />
          </div>
        </template>

        <section class="reports" aria-label="신고 목록">
          <h4>신고 {{ detail.reports.length }}건</h4>
          <ul class="report-list">
            <li v-for="report in detail.reports" :key="report.reportId" class="report">
              <div class="report-head">
                <span class="reason-chip">{{ reasonLabel(report.reasonType) }}</span>
                <strong>{{ report.reporter.nickname }}</strong>
                <span class="date">{{ formatDateTime(report.createdAt) }}</span>
                <AdminStatusBadge
                  class="report-status"
                  :label="labelOf(REPORT_STATUSES, report.status)"
                  :tone="
                    report.status === 'PENDING'
                      ? 'danger'
                      : report.status === 'RESOLVED'
                        ? 'success'
                        : 'muted'
                  "
                />
              </div>
              <p v-if="report.reasonDetail" class="report-detail">{{ report.reasonDetail }}</p>
              <p v-if="report.handledAt" class="handled">
                {{ report.handledByNickname ?? '관리자' }} · {{ formatDateTime(report.handledAt) }}
              </p>
            </li>
          </ul>
        </section>
      </template>

      <template v-if="detail && detail.pendingCount > 0" #footer>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="busy"
          @click="openHandle('REJECT')"
        >
          반려
        </button>
        <button
          type="button"
          class="btn btn-danger"
          :disabled="busy"
          @click="openHandle('RESOLVE')"
        >
          신고 처리
        </button>
      </template>
    </AdminDetailDrawer>

    <AppModal
      v-model:open="handleOpen"
      :title="handleAction === 'RESOLVE' ? '신고 처리' : '신고 반려'"
    >
      <form
        v-if="detail"
        id="report-handle-form"
        class="handle-form"
        @submit.prevent="submitHandle"
      >
        <p class="handle-lead">
          이 {{ targetLabel(detail.targetType) }}에 들어온 대기 중 신고
          <strong>{{ detail.pendingCount }}건</strong>을 한꺼번에
          {{ handleAction === 'RESOLVE' ? '처리 완료로' : '반려로' }} 바꿔요.
        </p>

        <template v-if="handleAction === 'RESOLVE'">
          <label class="check" :class="{ disabled: detail.targetDeleted || detail.targetHidden }">
            <input
              v-model="hideTarget"
              type="checkbox"
              :disabled="detail.targetDeleted || detail.targetHidden"
            />
            <span>
              {{ targetLabel(detail.targetType) }} 숨기기
              <small v-if="detail.targetHidden">(이미 숨겨져 있어요)</small>
              <small v-else-if="detail.targetDeleted">(삭제된 대상)</small>
            </span>
          </label>
          <label class="check" :class="{ disabled: !canSuspend }">
            <input v-model="suspendWriter" type="checkbox" :disabled="!canSuspend" />
            <span>
              작성자 이용 정지
              <small v-if="detail.writer">({{ detail.writer.nickname }})</small>
            </span>
          </label>
          <label v-if="suspendWriter" class="reason-field">
            <span class="label">정지 사유</span>
            <textarea
              v-model="suspendReason"
              class="input"
              :class="{ invalid: touched && reasonError }"
              rows="3"
              :maxlength="SUSPEND_REASON_MAX + 50"
              placeholder="회원에게 보여 줄 정지 사유를 적어 주세요."
              :aria-invalid="touched && !!reasonError"
            />
            <span v-if="touched && reasonError" class="error">{{ reasonError }}</span>
          </label>
        </template>

        <label v-else class="check" :class="{ disabled: !detail.targetHidden }">
          <input v-model="restoreTarget" type="checkbox" :disabled="!detail.targetHidden" />
          <span>
            숨겨진 {{ targetLabel(detail.targetType) }} 다시 공개하기
            <small v-if="!detail.targetHidden">(숨겨져 있지 않아요)</small>
            <small v-else>(신고가 쌓여 자동으로 숨겨졌을 수 있어요)</small>
          </span>
        </label>
      </form>
      <template #footer>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="busy"
          @click="handleOpen = false"
        >
          취소
        </button>
        <button
          type="submit"
          form="report-handle-form"
          class="btn"
          :class="handleAction === 'RESOLVE' ? 'btn-danger' : 'btn-primary'"
          :disabled="busy"
        >
          {{ busy ? '처리 중…' : handleAction === 'RESOLVE' ? '처리' : '반려' }}
        </button>
      </template>
    </AppModal>
  </section>
</template>

<style scoped>
.admin-list-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-width: 1400px;
}

.status-tabs {
  display: flex;
  gap: 4px;
  border-bottom: 1px solid var(--color-border);
}

.status-tab {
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

.status-tab:hover {
  color: var(--color-text);
}

.status-tab.active {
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

.target-cell {
  display: inline-flex;
  align-items: flex-start;
  gap: 8px;
}

.target-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.board-title {
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.preview {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow-wrap: anywhere;
}

.preview.deleted {
  color: var(--color-text-muted);
}

.count.many {
  color: var(--color-danger);
}

.reasons {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.reason-chip {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.date {
  color: var(--color-text-sub);
  font-size: 13px;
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

.target-title {
  margin: 0 0 4px;
  font-size: 17px;
  overflow-wrap: anywhere;
}

.meta {
  margin: 0 0 12px;
  color: var(--color-text-sub);
  font-size: 13px;
}

.note {
  margin: 0 0 12px;
  font-size: 13px;
}

.target-body {
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-subtle);
  overflow-wrap: anywhere;
}

.reports {
  margin-top: 20px;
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

.report-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.report-status {
  margin-left: auto;
}

.report-detail {
  margin: 6px 0 0;
  font-size: 14px;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.handled {
  margin: 4px 0 0;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.handle-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.handle-lead {
  margin: 0;
}

.check {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  font-size: 14.5px;
  cursor: pointer;
}

.check input {
  margin-top: 3px;
}

.check.disabled {
  color: var(--color-text-muted);
  cursor: default;
}

.check small {
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.reason-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding-left: 24px;
}

.reason-field textarea {
  resize: vertical;
}

.label {
  font-size: 13.5px;
  font-weight: 600;
}

.error {
  color: var(--color-danger);
  font-size: 12.5px;
}
</style>
