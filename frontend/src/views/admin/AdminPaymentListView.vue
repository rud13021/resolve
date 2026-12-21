<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { getAdminMembership, getAdminPaymentSummary, getAdminPayments } from '@/api/admin'
import AdminBarList from '@/components/admin/AdminBarList.vue'
import AdminDetailDrawer from '@/components/admin/AdminDetailDrawer.vue'
import AdminFilterBar from '@/components/admin/AdminFilterBar.vue'
import AdminStatCard from '@/components/admin/AdminStatCard.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import AdminTrendChart from '@/components/admin/AdminTrendChart.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { PAYMENT_PLANS, PAYMENT_STATUSES, formatWon, labelOf, toneOf } from '@/constants/admin'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/**
 * 결제 조회 (F1333). 조회만 한다: 환불 · 결제 취소 · 크레딧 지급은 이 화면에서 할 수 없다.
 * 위: 기간 매출 집계(결제 완료 = 승인일, 취소 = 취소일 기준). 아래: 주문 목록(주문일 기준 필터).
 */
const PAGE_SIZE = 20
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/
const RANGES = [
  { value: 7, label: '7일' },
  { value: 30, label: '30일' },
  { value: 90, label: '90일' },
]

const { page, detailId, pick, updateQuery, changePage, openDetail, closeDetail } = useAdminQuery()

/* ───── 매출 집계 ───── */
const days = computed(() => Number(pick('days', ['7', '30', '90']) ?? 30))
const summary = ref(null)
const summaryLoading = ref(true)
const summaryError = ref('')

async function loadSummary() {
  summaryLoading.value = true
  summaryError.value = ''
  try {
    const { data } = await getAdminPaymentSummary(days.value)
    summary.value = data
  } catch (error) {
    summaryError.value = getAdminErrorMessage(error, '매출 집계를 불러오지 못했어요.')
  } finally {
    summaryLoading.value = false
  }
}
watch(days, loadSummary, { immediate: true })

const setRange = (value) => updateQuery({ days: value === 30 ? undefined : value })

const cards = computed(() => {
  const s = summary.value
  return [
    {
      label: `${days.value}일 매출`,
      value: s ? formatWon(s.revenue) : null,
      hint: s ? `결제 완료 ${s.paidOrders.toLocaleString()}건` : '',
    },
    {
      label: '취소 금액',
      value: s ? formatWon(s.canceledAmount) : null,
      hint: s ? `취소 ${s.canceledOrders.toLocaleString()}건` : '',
      tone: s?.canceledOrders ? 'warn' : 'default',
    },
    {
      label: '건당 평균',
      value: s ? (s.paidOrders ? formatWon(Math.round(s.revenue / s.paidOrders)) : '–') : null,
      hint: '결제 완료 기준',
    },
    {
      label: 'PRO 이용 중',
      value: s ? `${s.proActiveMembers.toLocaleString()}명` : null,
      hint: '지금 만료 전인 회원',
    },
  ]
})

const revenuePoints = computed(() =>
  (summary.value?.daily ?? []).map((d) => ({ date: d.date, value: d.revenue })),
)
const planItems = computed(() =>
  (summary.value?.byPlan ?? []).map((p) => ({
    key: p.planCode,
    label: p.planName ?? p.planCode,
    sub: `${p.orders.toLocaleString()}건`,
    value: p.revenue,
    display: formatWon(p.revenue),
  })),
)

/* ───── 주문 목록 ───── */
const SELECTS = [
  { key: 'status', label: '상태', options: PAYMENT_STATUSES },
  { key: 'planCode', label: '상품', options: PAYMENT_PLANS },
]

const COLUMNS = [
  { key: 'createdAt', label: '주문일', nowrap: true },
  { key: 'member', label: '회원' },
  { key: 'orderName', label: '상품' },
  { key: 'amount', label: '금액', align: 'right', nowrap: true },
  { key: 'status', label: '상태', nowrap: true },
  { key: 'method', label: '결제 수단', nowrap: true },
]

const datePick = (key) => {
  const value = pick(key)
  return value && DATE_RE.test(value) ? value : undefined
}

const filters = computed(() => ({
  status: pick(
    'status',
    PAYMENT_STATUSES.map((s) => s.value),
  ),
  planCode: pick(
    'planCode',
    PAYMENT_PLANS.map((p) => p.value),
  ),
  memberId:
    pick('memberId') && /^\d+$/.test(pick('memberId')) ? Number(pick('memberId')) : undefined,
  keyword: pick('keyword'),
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
    const { data } = await getAdminPayments({ ...filters.value, size: PAGE_SIZE })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getAdminErrorMessage(error, '주문 목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}
watch(filters, load, { immediate: true, deep: true })

function setDate(key, value) {
  updateQuery({ [key]: value || undefined, page: undefined })
}

const totalText = computed(() =>
  result.value ? `총 ${result.value.totalElements.toLocaleString()}건` : '',
)

/* ───── 주문 상세 + 회원 멤버십 ───── */
const selected = computed(
  () => result.value?.content.find((p) => p.paymentId === detailId.value) ?? null,
)
const drawerOpen = computed({
  get: () => selected.value !== null,
  set: (value) => {
    if (!value) closeDetail()
  },
})

const membership = ref(null)
const membershipError = ref('')
watch(
  () => selected.value?.memberId,
  async (memberId) => {
    membership.value = null
    membershipError.value = ''
    if (!memberId) return
    try {
      const { data } = await getAdminMembership(memberId)
      if (selected.value?.memberId === memberId) membership.value = data
    } catch (error) {
      membershipError.value = getAdminErrorMessage(error, '멤버십을 불러오지 못했어요.')
    }
  },
  { immediate: true },
)
</script>

<template>
  <section class="payment-page">
    <div class="page-head">
      <p class="lead">조회 전용이에요. 환불 · 결제 취소 · 크레딧 지급은 여기서 할 수 없어요.</p>
      <div class="range-tabs" role="tablist" aria-label="집계 기간">
        <button
          v-for="range in RANGES"
          :key="range.value"
          type="button"
          role="tab"
          class="range-tab"
          :class="{ active: days === range.value }"
          :aria-selected="days === range.value"
          @click="setRange(range.value)"
        >
          {{ range.label }}
        </button>
      </div>
    </div>

    <p v-if="summaryError" class="alert alert-error" role="alert">
      {{ summaryError }}
      <button type="button" class="btn-link" @click="loadSummary">다시 시도</button>
    </p>

    <div class="stat-grid">
      <AdminStatCard
        v-for="card in cards"
        :key="card.label"
        v-bind="card"
        :loading="summaryLoading && !summary"
      />
    </div>

    <div class="grid-2">
      <section class="card" aria-labelledby="revenue-title">
        <h2 id="revenue-title" class="section-title">일별 매출</h2>
        <div v-if="summaryLoading && !summary" class="skeleton chart-skeleton" />
        <AdminTrendChart
          v-else-if="summary"
          :class="{ dimmed: summaryLoading }"
          title="결제 완료 금액"
          unit="원"
          :points="revenuePoints"
        />
      </section>
      <section class="card" aria-labelledby="plan-title">
        <h2 id="plan-title" class="section-title">상품별 매출</h2>
        <p v-if="summary && !planItems.length" class="empty">
          이 기간에 결제 완료된 주문이 없어요.
        </p>
        <AdminBarList v-else-if="planItems.length" label="상품별 매출" :items="planItems" />
      </section>
    </div>

    <h2 class="section-title list-title">주문 목록</h2>
    <AdminFilterBar :selects="SELECTS" placeholder="주문번호 · 이메일 · 닉네임">
      <label class="date-field">
        <span>주문일</span>
        <input
          class="input"
          type="date"
          :value="filters.from ?? ''"
          :max="filters.to"
          aria-label="주문일 시작"
          @change="setDate('from', $event.target.value)"
        />
      </label>
      <label class="date-field">
        <span>~</span>
        <input
          class="input"
          type="date"
          :value="filters.to ?? ''"
          :min="filters.from"
          aria-label="주문일 끝"
          @change="setDate('to', $event.target.value)"
        />
      </label>
    </AdminFilterBar>
    <div class="list-sub">
      <span v-if="filters.memberId" class="target-filter">
        회원 #{{ filters.memberId }} 의 주문만 보는 중
        <button
          type="button"
          class="btn-link"
          @click="updateQuery({ memberId: undefined, page: undefined })"
        >
          해제
        </button>
      </span>
      <span class="total">{{ totalText }}</span>
    </div>

    <AdminTable
      :columns="COLUMNS"
      :rows="result?.content ?? []"
      row-key="paymentId"
      :loading="loading"
      :error="errorMessage"
      empty-text="조건에 맞는 주문이 없어요."
      :selected-key="detailId"
      @row-click="(row) => openDetail(row.paymentId)"
      @retry="load"
    >
      <template #cell-createdAt="{ row }">
        <span class="sub">{{ formatDateTime(row.createdAt) }}</span>
      </template>
      <template #cell-member="{ row }">
        {{ row.memberNickname ?? `회원 #${row.memberId}` }}
      </template>
      <template #cell-amount="{ row }">
        <span class="amount">{{ formatWon(row.amount) }}</span>
      </template>
      <template #cell-status="{ row }">
        <AdminStatusBadge
          :label="labelOf(PAYMENT_STATUSES, row.status)"
          :tone="toneOf(PAYMENT_STATUSES, row.status)"
        />
      </template>
      <template #cell-method="{ row }">
        <span class="sub">{{ row.method ?? '–' }}</span>
      </template>
    </AdminTable>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />

    <AdminDetailDrawer v-model:open="drawerOpen" title="주문 상세">
      <template v-if="selected">
        <p class="drawer-head">
          <AdminStatusBadge
            :label="labelOf(PAYMENT_STATUSES, selected.status)"
            :tone="toneOf(PAYMENT_STATUSES, selected.status)"
          />
          <strong class="amount">{{ formatWon(selected.amount) }}</strong>
        </p>
        <dl class="info">
          <dt>주문번호</dt>
          <dd>
            <code>{{ selected.orderId }}</code>
          </dd>
          <dt>상품</dt>
          <dd>
            {{ selected.orderName }} <span class="sub">({{ selected.planCode }})</span>
          </dd>
          <dt>결제 수단</dt>
          <dd>{{ selected.method ?? '–' }}</dd>
          <dt>주문</dt>
          <dd>{{ formatDateTime(selected.createdAt) }}</dd>
          <dt>승인</dt>
          <dd>{{ selected.approvedAt ? formatDateTime(selected.approvedAt) : '–' }}</dd>
          <template v-if="selected.canceledAt || selected.cancelReason">
            <dt>취소</dt>
            <dd>{{ selected.canceledAt ? formatDateTime(selected.canceledAt) : '–' }}</dd>
            <dt>취소 사유</dt>
            <dd>{{ selected.cancelReason ?? '–' }}</dd>
          </template>
        </dl>

        <h4 class="sub-title">회원</h4>
        <dl class="info">
          <dt>회원</dt>
          <dd>
            <RouterLink :to="{ name: 'admin-members', query: { detail: selected.memberId } }">
              {{ selected.memberNickname ?? '(탈퇴 회원)' }} #{{ selected.memberId }}
            </RouterLink>
          </dd>
          <dt>이메일</dt>
          <dd>{{ selected.memberEmail ?? '–' }}</dd>
        </dl>
        <p v-if="membershipError" class="alert alert-error">{{ membershipError }}</p>
        <dl v-else-if="membership" class="info membership">
          <dt>플랜</dt>
          <dd>
            <AdminStatusBadge
              :label="membership.proActive ? 'PRO 이용 중' : 'FREE'"
              :tone="membership.proActive ? 'primary' : 'muted'"
            />
            <span v-if="membership.proExpiresAt" class="sub">
              {{ membership.proActive ? '' : '만료 ·' }}
              {{ formatDateTime(membership.proExpiresAt) }}까지
            </span>
          </dd>
          <dt>AI 크레딧</dt>
          <dd>{{ membership.aiCredits.toLocaleString() }}</dd>
          <dt>결제 합계</dt>
          <dd>
            {{ formatWon(membership.totalPaid) }} · {{ membership.paidOrders.toLocaleString() }}건
            <button
              v-if="filters.memberId !== selected.memberId"
              type="button"
              class="btn-link"
              @click="
                updateQuery({ memberId: selected.memberId, detail: undefined, page: undefined })
              "
            >
              이 회원 주문만 보기
            </button>
          </dd>
        </dl>
        <p class="hint">결제 키 · 영수증 · 카드 정보는 관리자 화면에 보여 주지 않아요.</p>
      </template>
    </AdminDetailDrawer>
  </section>
</template>

<style scoped>
.payment-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-width: 1400px;
}

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.lead {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
}

.range-tabs {
  display: flex;
  gap: 4px;
}

.range-tab {
  padding: 6px 12px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.range-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.grid-2 {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(320px, 1fr);
  gap: 20px;
  align-items: start;
}

.section-title {
  margin: 0 0 12px;
  font-size: 16px;
}

.list-title {
  margin: 10px 0 0;
}

.chart-skeleton {
  height: 180px;
}

.dimmed {
  opacity: 0.5;
}

.empty {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
}

.list-sub {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: -4px;
}

.target-filter {
  color: var(--color-text-sub);
  font-size: 13.5px;
}

.total {
  margin-left: auto;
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

.sub {
  color: var(--color-text-sub);
}

.amount {
  font-variant-numeric: tabular-nums;
}

.drawer-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0 0 16px;
  font-size: 18px;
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

.membership {
  margin-top: 10px;
}

.hint {
  margin: 20px 0 0;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

@media (max-width: 1100px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .grid-2 {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
