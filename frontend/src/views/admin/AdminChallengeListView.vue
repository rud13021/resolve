<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import {
  closeAdminChallenge,
  deleteAdminChallenge,
  getAdminChallenge,
  getAdminChallenges,
} from '@/api/admin'
import AdminConfirmModal from '@/components/admin/AdminConfirmModal.vue'
import AdminDetailDrawer from '@/components/admin/AdminDetailDrawer.vue'
import AdminFilterBar from '@/components/admin/AdminFilterBar.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { CHALLENGE_PHASES, labelOf, toneOf } from '@/constants/admin'
import { useToastStore } from '@/stores/toast'
import { goalTypeOf } from '@/utils/challenge'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/**
 * 챌린지 관리 (F1320): 단계 · 공식 여부 · 검색 필터, 참여자 수 · 완주율.
 * 상세 패널에서 강제 종료(종료일을 어제로)와 강제 삭제를 한다. 공식 챌린지는 일반 챌린지 폼으로 연다.
 */
const PAGE_SIZE = 20
const toast = useToastStore()
const { page, detailId, pick, changePage, openDetail, closeDetail } = useAdminQuery()

const SELECTS = [
  { key: 'status', label: '단계', options: CHALLENGE_PHASES },
  {
    key: 'official',
    label: '종류',
    options: [
      { value: 'true', label: '공식' },
      { value: 'false', label: '일반' },
    ],
  },
]

const COLUMNS = [
  { key: 'title', label: '챌린지' },
  { key: 'creator', label: '개설자' },
  { key: 'period', label: '기간', nowrap: true },
  { key: 'phase', label: '단계', nowrap: true },
  { key: 'participantCount', label: '참여자', align: 'right', nowrap: true },
  { key: 'completionRate', label: '완주율', align: 'right', nowrap: true },
]

const filters = computed(() => ({
  status: pick(
    'status',
    CHALLENGE_PHASES.map((p) => p.value),
  ),
  official: pick('official', ['true', 'false']),
  keyword: pick('keyword'),
  page: page.value,
}))

const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getAdminChallenges({ ...filters.value, size: PAGE_SIZE })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getAdminErrorMessage(error, '챌린지 목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}
watch(filters, load, { immediate: true, deep: true })

const rateText = (rate) => (rate === null || rate === undefined ? '–' : `${rate}%`)
const periodText = (c) => `${c.startDate} ~ ${c.endDate}`

/* ───── 상세 ───── */
const detail = ref(null)
const detailLoading = ref(false)
const detailError = ref('')

async function loadDetail(id) {
  detailLoading.value = true
  detailError.value = ''
  try {
    const { data } = await getAdminChallenge(id)
    detail.value = data
  } catch (error) {
    detail.value = null
    detailError.value = getAdminErrorMessage(error, '챌린지를 불러오지 못했어요.')
  } finally {
    detailLoading.value = false
  }
}
watch(
  detailId,
  (id) => {
    if (id === null) detail.value = null
    else loadDetail(id)
  },
  { immediate: true },
)

const drawerOpen = computed({
  get: () => detailId.value !== null,
  set: (value) => {
    if (!value) closeDetail()
  },
})

const goalText = computed(() => {
  if (!detail.value) return ''
  const goal = goalTypeOf(detail.value.goalType)
  const daily = detail.value.dailyMin ? ` (하루 ${detail.value.dailyMin}문제 이상)` : ''
  return `${goal?.label ?? detail.value.goalType} ${detail.value.targetCount}${goal?.unit ?? ''}${daily}`
})

// 오늘 시작했거나 시작 전이면 종료할 수 없다 (어제로 당기면 시작일보다 앞선다). 그런 챌린지는 삭제한다.
const canClose = computed(
  () => detail.value?.phase === 'ongoing' && detail.value.startDate < todayText(),
)
function todayText() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul' }).format(new Date())
}

/* ───── 조치 ───── */
const busy = ref(false)
const closeOpen = ref(false)
const deleteOpen = ref(false)

async function confirmClose() {
  busy.value = true
  try {
    const { data } = await closeAdminChallenge(detail.value.challengeId)
    detail.value = data
    closeOpen.value = false
    toast.success('챌린지를 종료했어요.')
    load()
  } catch (error) {
    toast.error(getAdminErrorMessage(error, '챌린지를 종료하지 못했어요.'))
  } finally {
    busy.value = false
  }
}

async function confirmDelete() {
  busy.value = true
  try {
    await deleteAdminChallenge(detail.value.challengeId)
    deleteOpen.value = false
    toast.success('챌린지를 삭제했어요.')
    closeDetail()
    load()
  } catch (error) {
    toast.error(getAdminErrorMessage(error, '챌린지를 삭제하지 못했어요.'))
  } finally {
    busy.value = false
  }
}

const totalText = computed(() =>
  result.value ? `총 ${result.value.totalElements.toLocaleString()}개` : '',
)
</script>

<template>
  <section class="admin-list-page">
    <div class="list-head">
      <AdminFilterBar :selects="SELECTS" placeholder="제목 · 개설자 닉네임" />
      <RouterLink :to="{ name: 'admin-challenge-new' }" class="btn btn-primary">
        공식 챌린지 열기
      </RouterLink>
    </div>
    <p class="total">{{ totalText }}</p>

    <AdminTable
      :columns="COLUMNS"
      :rows="result?.content ?? []"
      row-key="challengeId"
      :loading="loading"
      :error="errorMessage"
      empty-text="조건에 맞는 챌린지가 없어요."
      :selected-key="detailId"
      @row-click="(row) => openDetail(row.challengeId)"
      @retry="load"
    >
      <template #cell-title="{ row }">
        <span class="title-cell">
          <AdminStatusBadge v-if="row.official" label="공식" tone="primary" />
          <span class="title-text">{{ row.title }}</span>
        </span>
      </template>
      <template #cell-creator="{ row }">
        {{ row.creatorNickname ?? `회원 #${row.creatorId}` }}
      </template>
      <template #cell-period="{ row }">
        <span class="sub">{{ periodText(row) }}</span>
      </template>
      <template #cell-phase="{ row }">
        <AdminStatusBadge
          :label="labelOf(CHALLENGE_PHASES, row.phase)"
          :tone="toneOf(CHALLENGE_PHASES, row.phase)"
        />
      </template>
      <template #cell-participantCount="{ row }">
        {{ row.participantCount.toLocaleString() }}
      </template>
      <template #cell-completionRate="{ row }">{{ rateText(row.completionRate) }}</template>
    </AdminTable>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />

    <AdminDetailDrawer v-model:open="drawerOpen" title="챌린지 상세">
      <p v-if="detailLoading && !detail" class="state">불러오는 중…</p>
      <p v-else-if="detailError" class="alert alert-error" role="alert">{{ detailError }}</p>
      <template v-else-if="detail">
        <div class="drawer-head">
          <AdminStatusBadge
            :label="labelOf(CHALLENGE_PHASES, detail.phase)"
            :tone="toneOf(CHALLENGE_PHASES, detail.phase)"
          />
          <AdminStatusBadge v-if="detail.official" label="공식" tone="primary" />
        </div>
        <h3 class="drawer-title">{{ detail.title }}</h3>
        <p v-if="detail.description" class="description">{{ detail.description }}</p>

        <dl class="info">
          <dt>개설자</dt>
          <dd>
            <RouterLink :to="{ name: 'admin-members', query: { detail: detail.creatorId } }">
              {{ detail.creatorNickname ?? '(탈퇴 회원)' }} #{{ detail.creatorId }}
            </RouterLink>
          </dd>
          <dt>목표</dt>
          <dd>{{ goalText }}</dd>
          <dt>영역</dt>
          <dd>{{ detail.category }}</dd>
          <dt>기간</dt>
          <dd>{{ periodText(detail) }}</dd>
          <dt>정원</dt>
          <dd>{{ detail.maxParticipants ? `${detail.maxParticipants}명` : '제한 없음' }}</dd>
          <dt>개설일</dt>
          <dd>{{ formatDateTime(detail.createdAt) }}</dd>
        </dl>

        <h4 class="sub-title">참여 현황</h4>
        <dl class="info">
          <dt>참여자</dt>
          <dd>{{ detail.participantCount.toLocaleString() }}명 (참여 취소 제외)</dd>
          <dt>진행 중</dt>
          <dd>{{ detail.inProgressCount.toLocaleString() }}명</dd>
          <dt>완주</dt>
          <dd>
            {{ detail.completedCount.toLocaleString() }}명 · 완주율
            {{ rateText(detail.completionRate) }}
          </dd>
          <dt>참여 취소</dt>
          <dd>{{ detail.droppedCount.toLocaleString() }}명</dd>
        </dl>
        <p v-if="detail.phase === 'ongoing' && !canClose" class="hint">
          오늘 시작한 챌린지는 종료할 수 없어요. 필요하면 삭제해 주세요.
        </p>
      </template>

      <template v-if="detail" #footer>
        <RouterLink
          :to="{ name: 'challenge-detail', params: { challengeId: detail.challengeId } }"
          class="btn btn-secondary footer-left"
          target="_blank"
        >
          사용자 화면 ↗
        </RouterLink>
        <button
          v-if="canClose"
          type="button"
          class="btn btn-secondary"
          :disabled="busy"
          @click="closeOpen = true"
        >
          강제 종료
        </button>
        <button type="button" class="btn btn-danger" :disabled="busy" @click="deleteOpen = true">
          삭제
        </button>
      </template>
    </AdminDetailDrawer>

    <AdminConfirmModal
      v-model:open="closeOpen"
      title="챌린지 강제 종료"
      confirm-label="종료"
      danger
      :busy="busy"
      @confirm="confirmClose"
    >
      <p class="confirm-text">
        <strong>{{ detail?.title }}</strong
        ><br />
        종료일을 어제로 당겨 바로 끝내요. 진행 중인 {{ detail?.inProgressCount ?? 0 }}명은 지금
        진행도로 끝나고, 오늘부터 푼 문제는 세지 않아요. 이미 지급된 보상은 그대로예요. 되돌릴 수
        없어요.
      </p>
    </AdminConfirmModal>

    <AdminConfirmModal
      v-model:open="deleteOpen"
      title="챌린지 삭제"
      confirm-label="삭제"
      danger
      :busy="busy"
      @confirm="confirmDelete"
    >
      <p class="confirm-text">
        <strong>{{ detail?.title }}</strong
        ><br />
        참여자 {{ (detail?.participantCount ?? 0) + (detail?.droppedCount ?? 0) }}명의 참여 · 진행
        기록이 함께 지워져요. 이미 지급된 보상은 그대로예요. 되돌릴 수 없어요.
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

.list-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.total {
  min-height: 20px;
  margin: -4px 0 0;
  color: var(--color-text-sub);
  font-size: 13.5px;
  text-align: right;
}

.title-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.title-text {
  overflow-wrap: break-word;
}

.sub {
  color: var(--color-text-sub);
  font-variant-numeric: tabular-nums;
}

.state {
  color: var(--color-text-sub);
}

.drawer-head {
  display: flex;
  gap: 6px;
}

.drawer-title {
  margin: 10px 0 6px;
  font-size: 18px;
}

.description {
  margin: 0 0 16px;
  color: var(--color-text-sub);
  font-size: 14px;
  white-space: pre-line;
  overflow-wrap: anywhere;
}

.sub-title {
  margin: 20px 0 10px;
  font-size: 14.5px;
}

.info {
  display: grid;
  grid-template-columns: 90px minmax(0, 1fr);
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
  margin: 16px 0 0;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.footer-left {
  margin-right: auto;
}

.confirm-text {
  margin: 0;
  line-height: 1.6;
}
</style>
