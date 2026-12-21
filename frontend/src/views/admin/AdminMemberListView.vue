<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import {
  changeMemberStatus,
  getAdminMember,
  getAdminMemberAuditLogs,
  getAdminMembers,
  getAdminMembership,
} from '@/api/admin'
import AdminConfirmModal from '@/components/admin/AdminConfirmModal.vue'
import AdminDetailDrawer from '@/components/admin/AdminDetailDrawer.vue'
import AdminFilterBar from '@/components/admin/AdminFilterBar.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import {
  MEMBER_PROVIDERS,
  MEMBER_ROLES,
  MEMBER_STATUSES,
  SUSPEND_REASON_MAX,
  actionOf,
  auditSummary,
  auditTargetLink,
  labelOf,
} from '@/constants/admin'
import { useToastStore } from '@/stores/toast'
import { formatDate, formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/** 회원 관리: 검색 · 상태 / 가입 방식 / 권한 필터 · 페이징, 오른쪽 상세 패널에서 정지 / 해제 · 제재 이력 */
const PAGE_SIZE = 20

const toast = useToastStore()
const { page, detailId, pick, changePage, openDetail, closeDetail } = useAdminQuery()

const SELECTS = [
  { key: 'status', label: '상태', options: MEMBER_STATUSES },
  { key: 'provider', label: '가입 방식', options: MEMBER_PROVIDERS },
  { key: 'role', label: '권한', options: MEMBER_ROLES },
]

const COLUMNS = [
  { key: 'memberId', label: 'ID', width: '72px', nowrap: true },
  { key: 'nickname', label: '닉네임' },
  { key: 'email', label: '이메일 · 아이디' },
  { key: 'provider', label: '가입 방식', nowrap: true },
  { key: 'role', label: '권한', nowrap: true },
  { key: 'status', label: '상태', nowrap: true },
  { key: 'createdAt', label: '가입일', nowrap: true },
]

const filters = computed(() => ({
  keyword: pick('keyword'),
  status: pick(
    'status',
    MEMBER_STATUSES.map((s) => s.value),
  ),
  provider: pick(
    'provider',
    MEMBER_PROVIDERS.map((p) => p.value),
  ),
  role: pick(
    'role',
    MEMBER_ROLES.map((r) => r.value),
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
    const { data } = await getAdminMembers({ ...filters.value, size: PAGE_SIZE })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getAdminErrorMessage(error, '회원 목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(filters, load, { immediate: true, deep: true })

/* ───── 상세 패널 ───── */
const detail = ref(null)
const detailLoading = ref(false)
const detailError = ref('')

async function loadDetail(id) {
  detailLoading.value = true
  detailError.value = ''
  try {
    const { data } = await getAdminMember(id)
    if (detailId.value === id) detail.value = data
  } catch (error) {
    detail.value = null
    detailError.value = getAdminErrorMessage(error, '회원 정보를 불러오지 못했어요.')
  } finally {
    detailLoading.value = false
  }
}

/* 제재 이력: 정지 · 해제, 이 회원 글 · 댓글의 숨김 · 삭제 · 신고 처리 (최신 50건) */
const history = ref(null)
const historyError = ref('')

async function loadHistory(id) {
  historyError.value = ''
  try {
    const { data } = await getAdminMemberAuditLogs(id)
    if (detailId.value === id) history.value = data
  } catch (error) {
    history.value = null
    historyError.value = getAdminErrorMessage(error, '제재 이력을 불러오지 못했어요.')
  }
}

/* 멤버십: 플랜 · AI 크레딧 · 결제 합계 (조회 전용, F1333) */
const membership = ref(null)
const membershipError = ref('')

async function loadMembership(id) {
  membershipError.value = ''
  try {
    const { data } = await getAdminMembership(id)
    if (detailId.value === id) membership.value = data
  } catch (error) {
    membership.value = null
    membershipError.value = getAdminErrorMessage(error, '멤버십을 불러오지 못했어요.')
  }
}

watch(
  detailId,
  (id) => {
    detail.value = null
    history.value = null
    membership.value = null
    if (id !== null) {
      loadDetail(id)
      loadHistory(id)
      loadMembership(id)
    }
  },
  { immediate: true },
)

const drawerOpen = computed({
  get: () => detailId.value !== null,
  set: (value) => {
    if (!value) closeDetail()
  },
})

const statusOf = (value) => MEMBER_STATUSES.find((s) => s.value === value)

/* ───── 정지 / 해제 ───── */
const confirmMode = ref(null) // 'suspend' | 'activate' | null
const processing = ref(false)
const confirmOpen = computed({
  get: () => confirmMode.value !== null,
  set: (value) => {
    if (!value) confirmMode.value = null
  },
})

async function submitStatus(reason) {
  const member = detail.value
  if (!member) return
  const suspend = confirmMode.value === 'suspend'
  processing.value = true
  try {
    const { data } = await changeMemberStatus(
      member.memberId,
      // 해제 사유는 회원 정보에는 남지 않고 활동 로그에만 남는다.
      suspend ? { status: 'SUSPENDED', reason } : { status: 'ACTIVE', reason: reason || undefined },
    )
    detail.value = data
    loadHistory(member.memberId)
    toast.success(
      suspend
        ? `${member.nickname} 님을 정지했어요.`
        : `${member.nickname} 님의 정지를 해제했어요.`,
    )
    confirmMode.value = null
    await load()
  } catch (error) {
    // 자기 자신 · 다른 관리자(403), 탈퇴 회원(409) 등 서버 메시지를 그대로 보여 준다.
    toast.error(getAdminErrorMessage(error, '상태를 바꾸지 못했어요.'))
    confirmMode.value = null
  } finally {
    processing.value = false
  }
}

const filterSummary = computed(() =>
  result.value ? `총 ${result.value.totalElements.toLocaleString()}명` : '',
)
</script>

<template>
  <section class="admin-list-page">
    <div class="list-head">
      <AdminFilterBar :selects="SELECTS" placeholder="이메일 · 아이디 · 닉네임 검색" />
      <span class="total">{{ filterSummary }}</span>
    </div>

    <AdminTable
      :columns="COLUMNS"
      :rows="result?.content ?? []"
      row-key="memberId"
      :loading="loading"
      :error="errorMessage"
      empty-text="조건에 맞는 회원이 없어요."
      :selected-key="detailId"
      @row-click="(row) => openDetail(row.memberId)"
      @retry="load"
    >
      <template #cell-nickname="{ row }">
        <strong class="nickname">{{ row.nickname }}</strong>
        <span v-if="row.name" class="sub">{{ row.name }}</span>
      </template>
      <template #cell-email="{ row }">
        <span>{{ row.email }}</span>
        <span v-if="row.loginId" class="sub">@{{ row.loginId }}</span>
      </template>
      <template #cell-provider="{ row }">{{ labelOf(MEMBER_PROVIDERS, row.provider) }}</template>
      <template #cell-role="{ row }">
        <AdminStatusBadge v-if="row.role === 'ROLE_ADMIN'" label="관리자" tone="primary" />
        <span v-else class="sub-inline">일반</span>
      </template>
      <template #cell-status="{ row }">
        <AdminStatusBadge
          :label="statusOf(row.status)?.label ?? row.status"
          :tone="statusOf(row.status)?.tone"
        />
      </template>
      <template #cell-createdAt="{ row }">
        <span class="date">{{ formatDate(row.createdAt) }}</span>
      </template>
    </AdminTable>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />

    <AdminDetailDrawer v-model:open="drawerOpen" title="회원 상세">
      <div v-if="detailLoading && !detail" class="drawer-state">불러오는 중…</div>
      <div v-else-if="detailError" class="drawer-state">
        <p>{{ detailError }}</p>
        <button type="button" class="btn btn-secondary" @click="loadDetail(detailId)">
          다시 시도
        </button>
      </div>
      <template v-else-if="detail">
        <div class="profile">
          <span class="avatar" aria-hidden="true">{{ detail.nickname.slice(0, 1) }}</span>
          <div>
            <p class="profile-name">
              {{ detail.nickname }}
              <AdminStatusBadge
                :label="statusOf(detail.status)?.label ?? detail.status"
                :tone="statusOf(detail.status)?.tone"
              />
              <AdminStatusBadge v-if="detail.role === 'ROLE_ADMIN'" label="관리자" tone="primary" />
            </p>
            <p class="profile-sub">
              회원 #{{ detail.memberId }} · {{ formatDate(detail.createdAt) }} 가입
            </p>
          </div>
        </div>

        <section v-if="detail.status === 'SUSPENDED'" class="suspend-box" aria-label="정지 정보">
          <h3>정지 정보</h3>
          <dl class="info">
            <dt>사유</dt>
            <dd>{{ detail.suspendedReason }}</dd>
            <dt>시각</dt>
            <dd>{{ formatDateTime(detail.suspendedAt) }}</dd>
            <dt>처리자</dt>
            <dd>관리자 #{{ detail.suspendedBy }}</dd>
          </dl>
        </section>

        <section class="detail-section">
          <h3>기본 정보</h3>
          <dl class="info">
            <dt>이름</dt>
            <dd>{{ detail.name }}</dd>
            <dt>이메일</dt>
            <dd>{{ detail.email }}</dd>
            <dt>아이디</dt>
            <dd>{{ detail.loginId ?? '–' }}</dd>
            <dt>가입 방식</dt>
            <dd>{{ labelOf(MEMBER_PROVIDERS, detail.provider) }}</dd>
            <dt>학교급 · 학년</dt>
            <dd>{{ detail.schoolLevel }} {{ detail.grade ?? '' }}</dd>
            <dt>학습 목표</dt>
            <dd>{{ detail.targetLevel || '–' }}</dd>
            <dt>일일 목표</dt>
            <dd>{{ detail.dailyGoalCount }}문항</dd>
            <dt>정보 수정</dt>
            <dd>{{ formatDateTime(detail.updatedAt) }}</dd>
          </dl>
        </section>

        <section class="detail-section">
          <h3>활동 요약</h3>
          <div class="counts">
            <RouterLink
              :to="{ name: 'admin-boards', query: { memberId: detail.memberId } }"
              class="count-box link"
            >
              <strong>{{ detail.boardCount.toLocaleString() }}</strong>
              <span>작성 글 →</span>
            </RouterLink>
            <div class="count-box">
              <strong>{{ detail.commentCount.toLocaleString() }}</strong>
              <span>댓글</span>
            </div>
            <div class="count-box">
              <strong>{{ detail.solvedCount.toLocaleString() }}</strong>
              <span>문제 풀이</span>
            </div>
          </div>
          <p class="hint">글 · 댓글 수는 숨긴 것도 포함해요.</p>
        </section>

        <section class="detail-section" aria-labelledby="membership-title">
          <h3 id="membership-title">멤버십</h3>
          <p v-if="membershipError" class="hint">
            {{ membershipError }}
            <button type="button" class="btn-link" @click="loadMembership(detail.memberId)">
              다시 시도
            </button>
          </p>
          <p v-else-if="!membership" class="hint">불러오는 중…</p>
          <dl v-else class="info">
            <dt>플랜</dt>
            <dd>
              <AdminStatusBadge
                :label="membership.proActive ? 'PRO 이용 중' : 'FREE'"
                :tone="membership.proActive ? 'primary' : 'muted'"
              />
              <span v-if="membership.proExpiresAt" class="membership-until">
                {{ membership.proActive ? '' : '만료 ·' }}
                {{ formatDateTime(membership.proExpiresAt) }}까지
              </span>
            </dd>
            <dt>AI 크레딧</dt>
            <dd>{{ membership.aiCredits.toLocaleString() }}</dd>
            <dt>결제</dt>
            <dd>
              <RouterLink :to="{ name: 'admin-payments', query: { memberId: detail.memberId } }">
                {{ membership.totalPaid.toLocaleString() }}원 ·
                {{ membership.paidOrders.toLocaleString() }}건 →
              </RouterLink>
            </dd>
          </dl>
        </section>

        <section class="detail-section" aria-labelledby="history-title">
          <h3 id="history-title">제재 이력</h3>
          <p v-if="historyError" class="hint">
            {{ historyError }}
            <button type="button" class="btn-link" @click="loadHistory(detail.memberId)">
              다시 시도
            </button>
          </p>
          <p v-else-if="!history" class="hint">불러오는 중…</p>
          <p v-else-if="!history.length" class="hint">
            정지 · 숨김 · 삭제 · 신고 처리 이력이 없어요.
          </p>
          <ol v-else class="timeline">
            <li v-for="log in history" :key="log.logId" class="timeline-item">
              <span class="timeline-dot" :class="`tone-${actionOf(log.actionType).tone}`" />
              <div class="timeline-body">
                <p class="timeline-head">
                  <AdminStatusBadge
                    :label="actionOf(log.actionType).label"
                    :tone="actionOf(log.actionType).tone"
                  />
                  <RouterLink
                    v-if="log.targetType !== 'MEMBER' && auditTargetLink(log)"
                    :to="auditTargetLink(log)"
                    class="timeline-target"
                  >
                    {{ log.targetType === 'BOARD' ? '글' : '댓글' }} #{{ log.targetId }}
                  </RouterLink>
                </p>
                <p v-if="auditSummary(log)" class="timeline-text">{{ auditSummary(log) }}</p>
                <p class="timeline-meta">
                  {{ formatDateTime(log.createdAt) }} ·
                  {{ log.adminNickname ?? `관리자 #${log.adminId}` }}
                </p>
              </div>
            </li>
          </ol>
          <RouterLink
            v-if="history?.length"
            :to="{
              name: 'admin-audit-logs',
              query: { targetType: 'MEMBER', targetId: detail.memberId },
            }"
            class="history-more"
          >
            이 회원 대상 활동 로그 전체 →
          </RouterLink>
        </section>
      </template>

      <template v-if="detail" #footer>
        <button
          v-if="detail.status === 'SUSPENDED'"
          type="button"
          class="btn btn-primary"
          @click="confirmMode = 'activate'"
        >
          정지 해제
        </button>
        <button v-else type="button" class="btn btn-danger" @click="confirmMode = 'suspend'">
          회원 정지
        </button>
      </template>
    </AdminDetailDrawer>

    <AdminConfirmModal
      v-model:open="confirmOpen"
      :title="confirmMode === 'suspend' ? '회원 정지' : '정지 해제'"
      :confirm-label="confirmMode === 'suspend' ? '정지' : '해제'"
      :danger="confirmMode === 'suspend'"
      :reason-required="confirmMode === 'suspend'"
      :reason-optional="confirmMode === 'activate'"
      :reason-label="
        confirmMode === 'suspend' ? '정지 사유' : '해제 사유 (선택, 활동 로그에만 남아요)'
      "
      :reason-placeholder="
        confirmMode === 'suspend' ? '예: 욕설 게시글 반복' : '예: 이의 제기 확인, 기간 만료'
      "
      :reason-max="SUSPEND_REASON_MAX"
      :busy="processing"
      @confirm="submitStatus"
    >
      <p v-if="confirmMode === 'suspend'" class="confirm-text">
        <strong>{{ detail?.nickname }}</strong> 님을 정지할까요? 정지되면 바로 로그아웃되고 다시
        로그인할 수 없어요. 로그인 화면에 정지 사유가 보여요.
      </p>
      <p v-else class="confirm-text">
        <strong>{{ detail?.nickname }}</strong> 님의 정지를 해제할까요? 해제하면 다시 로그인할 수
        있어요.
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
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.total {
  color: var(--color-text-sub);
  font-size: 13.5px;
}

.nickname {
  font-weight: 700;
}

.sub {
  display: block;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.sub-inline {
  color: var(--color-text-sub);
}

.date {
  color: var(--color-text-sub);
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

.profile {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 20px;
}

.avatar {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 20px;
  font-weight: 800;
}

.profile-name {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  margin: 0;
  font-size: 17px;
  font-weight: 800;
}

.profile-sub {
  margin: 2px 0 0;
  color: var(--color-text-sub);
  font-size: 13px;
}

.suspend-box {
  margin-bottom: 20px;
  padding: 14px 16px;
  border: 1px solid #fecaca;
  border-radius: var(--radius-sm);
  background: var(--color-danger-bg);
}

.suspend-box h3 {
  color: var(--color-danger);
}

h3 {
  margin: 0 0 10px;
  font-size: 14px;
}

.detail-section + .detail-section {
  margin-top: 20px;
  padding-top: 20px;
  border-top: 1px solid var(--color-border);
}

.info {
  display: grid;
  grid-template-columns: 96px minmax(0, 1fr);
  gap: 8px 12px;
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

.membership-until {
  margin-left: 6px;
  color: var(--color-text-sub);
  font-size: 13px;
}

.counts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.count-box {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  font-size: 13px;
  color: var(--color-text-sub);
}

.count-box strong {
  color: var(--color-text);
  font-size: 20px;
  font-variant-numeric: tabular-nums;
}

.count-box.link:hover {
  border-color: var(--color-primary-border);
  background: var(--color-primary-soft);
}

.hint {
  margin: 8px 0 0;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.confirm-text {
  margin: 0;
}

.timeline {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.timeline-item {
  display: flex;
  gap: 10px;
}

.timeline-dot {
  flex-shrink: 0;
  width: 10px;
  height: 10px;
  margin-top: 6px;
  border-radius: 50%;
  background: var(--color-text-muted);
}

.timeline-dot.tone-danger {
  background: var(--color-danger);
}

.timeline-dot.tone-success {
  background: var(--color-success);
}

.timeline-dot.tone-warn {
  background: var(--color-warn);
}

.timeline-dot.tone-primary {
  background: var(--color-primary);
}

.timeline-body {
  min-width: 0;
}

.timeline-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
}

.timeline-target {
  color: var(--color-text-sub);
  font-size: 13px;
}

.timeline-target:hover {
  color: var(--color-primary);
}

.timeline-text {
  margin: 4px 0 0;
  font-size: 13.5px;
  overflow-wrap: anywhere;
}

.timeline-meta {
  margin: 2px 0 0;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.history-more {
  display: inline-block;
  margin-top: 12px;
  color: var(--color-text-sub);
  font-size: 13px;
}

.history-more:hover {
  color: var(--color-primary);
}
</style>
