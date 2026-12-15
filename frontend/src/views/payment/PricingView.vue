<script setup>
import { loadTossPayments } from '@tosspayments/tosspayments-sdk'
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  cancelPaymentOrder,
  getMyPaymentOrders,
  getPaymentPlans,
  preparePayment,
} from '@/api/payment'
import { useAuthStore } from '@/stores/auth'
import { useMembershipStore } from '@/stores/membership'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const membership = useMembershipStore()

const activeTab = ref(route.query.tab === 'orders' ? 'orders' : 'plans')
const plans = ref([])
const orders = ref([])
const loadingPlans = ref(true)
const loadingOrders = ref(false)
const payingPlanCode = ref('')
const cancelingOrderId = ref('')
const errorMessage = ref('')
const noticeMessage = ref('')

const highlightPlan = computed(() => String(route.query.highlight || ''))
const passPlans = computed(() => plans.value.filter((p) => p.category === 'PASS'))
const creditPlans = computed(() => plans.value.filter((p) => p.category === 'CREDIT'))

function formatPrice(amount) {
  return `${Number(amount || 0).toLocaleString()}원`
}

function statusLabel(status) {
  if (status === 'DONE') return '결제 완료'
  if (status === 'CANCELED') return '환불 완료'
  if (status === 'FAILED') return '결제 실패'
  return status
}

async function fetchPlans() {
  loadingPlans.value = true
  try {
    const { data } = await getPaymentPlans()
    plans.value = data ?? []
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '요금제 정보를 불러오지 못했어요.')
  } finally {
    loadingPlans.value = false
  }
}

async function fetchOrders() {
  if (!auth.isLoggedIn) return
  loadingOrders.value = true
  try {
    const { data } = await getMyPaymentOrders({ page: 0, size: 30 })
    orders.value = data?.content ?? []
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '결제 내역을 불러오지 못했어요.')
  } finally {
    loadingOrders.value = false
  }
}

async function handlePurchase(plan) {
  errorMessage.value = ''
  noticeMessage.value = ''

  if (!auth.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }

  const clientKey = import.meta.env.VITE_TOSS_CLIENT_KEY?.trim()
  if (!clientKey) {
    errorMessage.value =
      '토스페이먼츠 테스트 클라이언트 키(VITE_TOSS_CLIENT_KEY)가 설정되지 않았습니다.'
    return
  }

  payingPlanCode.value = plan.planCode
  try {
    // 1. 서버에서 공식 가격으로 주문(READY) 생성
    const { data: order } = await preparePayment(plan.planCode)

    // 2. 토스페이먼츠 SDK v2 결제창 실행 (동적 origin 콜백으로 로컬·터널·배포 모두 호환)
    const tossPayments = await loadTossPayments(clientKey)
    const payment = tossPayments.payment({ customerKey: order.customerKey })

    await payment.requestPayment({
      method: 'CARD',
      amount: {
        currency: 'KRW',
        value: order.amount,
      },
      orderId: order.orderId,
      orderName: order.orderName,
      successUrl: `${window.location.origin}/payments/success`,
      failUrl: `${window.location.origin}/payments/fail`,
      customerEmail: order.customerEmail,
      customerName: order.customerName,
      card: {
        useEscrow: false,
        flowMode: 'DEFAULT',
        useCardPoint: false,
        useAppCardOnly: false,
      },
    })
  } catch (error) {
    const code = error?.code || ''
    if (code === 'USER_CANCEL' || code === 'PAY_PROCESS_CANCELED') {
      noticeMessage.value = '결제창을 닫았습니다. 원하실 때 다시 진행해 주세요.'
    } else {
      errorMessage.value = getErrorMessage(error, error?.message || '결제 요청 중 오류가 발생했어요.')
    }
  } finally {
    payingPlanCode.value = ''
  }
}

async function handleCancelOrder(order) {
  errorMessage.value = ''
  noticeMessage.value = ''
  const ok = window.confirm(
    `[${order.orderName} (${formatPrice(order.amount)})] 결제를 취소(환불)할까요?\n지급된 PRO 기간 또는 크레딧이 함께 회수됩니다.`,
  )
  if (!ok) return

  cancelingOrderId.value = order.orderId
  try {
    const { data } = await cancelPaymentOrder(order.orderId, '사용자 요청에 의한 결제 취소')
    if (data?.membership) {
      membership.setStatus(data.membership)
    }
    noticeMessage.value = `[${order.orderName}] 결제가 정상적으로 취소되었습니다.`
    await fetchOrders()
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '결제 취소에 실패했어요.')
  } finally {
    cancelingOrderId.value = ''
  }
}

function switchTab(tab) {
  activeTab.value = tab
  router.replace({ name: 'pricing', query: tab === 'orders' ? { tab: 'orders' } : {} })
  if (tab === 'orders' && auth.isLoggedIn) {
    fetchOrders()
  }
}

watch(
  () => route.query.tab,
  (tab) => {
    activeTab.value = tab === 'orders' ? 'orders' : 'plans'
  },
)

onMounted(async () => {
  await fetchPlans()
  if (auth.isLoggedIn) {
    membership.fetchStatus()
    if (activeTab.value === 'orders') {
      fetchOrders()
    }
  }
})
</script>

<template>
  <section class="pricing-page">
    <!-- 상단 헤더 -->
    <div class="page-head">
      <div>
        <span class="page-kicker">MEMBERSHIP &amp; AI CREDITS</span>
        <h1 class="page-title">Re:Solve 멤버십 · AI 크레딧</h1>
        <p class="page-sub">
          문제은행 · 3분 진단 · 개념 트레일 · 지식 그래프 · 오답 시험지 PDF는 평생 무료!
          필요할 때만 부담 없는 학생 요금으로 AI 첨삭을 확장하세요.
        </p>
      </div>
    </div>

    <!-- 내 현재 멤버십 현황 배너 (로그인 시) -->
    <article v-if="auth.isLoggedIn && membership.status" class="card status-banner"
      :class="{ 'is-pro': membership.isPro }">
      <div class="status-left">
        <div class="status-badges">
          <span class="plan-pill" :class="membership.isPro ? 'pp-pro' : 'pp-free'">
            {{ membership.isPro ? 'PRO 멤버십 이용 중' : 'Basic 무료 플랜' }}
          </span>
          <span v-if="membership.isPro" class="pro-dday">
            D-{{ membership.remainingProDays }} ({{ formatDateTime(membership.status.proExpiresAt) }}까지)
          </span>
        </div>
        <p class="status-copy">
          <template v-if="membership.isPro">
            AI 개념 역추적 튜터 · 손글씨 Vision 과정 채점 · AI 주간 리포트를
            <strong>무제한</strong>으로 이용할 수 있습니다.
          </template>
          <template v-else>
            오늘 무료 AI 코칭
            <strong>{{ membership.dailyFreeRemaining }} / {{ membership.dailyFreeLimit }}회</strong>
            남음 (매일 한국시간 00시 초기화) · 보유 크레딧
            <strong>{{ membership.aiCredits }}회</strong>
          </template>
        </p>
      </div>

      <div class="status-metrics">
        <div class="smetric">
          <span class="sm-label">오늘 무료 잔여</span>
          <strong>
            {{
              membership.isPro
                ? '무제한'
                : `${membership.dailyFreeRemaining}/${membership.dailyFreeLimit}`
            }}
          </strong>
        </div>
        <div class="smetric">
          <span class="sm-label">영구 크레딧</span>
          <strong>{{ membership.aiCredits }}회</strong>
        </div>
      </div>
    </article>

    <!-- 탭 전환 -->
    <nav class="sub-tabs" role="tablist">
      <button type="button" role="tab" :aria-selected="activeTab === 'plans'" class="stab"
        :class="{ active: activeTab === 'plans' }" @click="switchTab('plans')">
        요금제 · 크레딧 충전
      </button>
      <button v-if="auth.isLoggedIn" type="button" role="tab" :aria-selected="activeTab === 'orders'" class="stab"
        :class="{ active: activeTab === 'orders' }" @click="switchTab('orders')">
        결제 내역 · 영수증 · 환불
      </button>
    </nav>

    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>
    <p v-if="noticeMessage" class="alert alert-info" role="status">{{ noticeMessage }}</p>

    <!-- TAB 1: 요금제 & 크레딧 -->
    <template v-if="activeTab === 'plans'">
      <div v-if="loadingPlans" class="plan-grid">
        <div v-for="n in 3" :key="n" class="card">
          <div class="skeleton" style="height: 22px; width: 40%; margin-bottom: 12px"></div>
          <div class="skeleton" style="height: 36px; width: 60%; margin-bottom: 16px"></div>
          <div class="skeleton" style="height: 44px; width: 100%"></div>
        </div>
      </div>

      <template v-else>
        <!-- 섹션 A: 무제한 기간제 패스 -->
        <section class="plan-section">
          <div class="sec-head">
            <h2>⚡ 무제한 PRO 기간제 패스</h2>
            <span>자동 결제 없는 1회성 단건 결제 · 기간 종료 시 자동 무료 전환</span>
          </div>

          <div class="plan-grid">
            <article v-for="plan in passPlans" :key="plan.planCode" class="card plan-card" :class="{
              'is-recommended': plan.recommended || highlightPlan === plan.planCode,
            }">
              <div class="plan-top">
                <span class="plan-badge" :class="{ 'pb-hot': plan.recommended }">
                  {{ plan.badge }}
                </span>
                <span class="plan-unit">{{ plan.grantDays }}일 무제한</span>
              </div>

              <h3 class="plan-name">{{ plan.name }}</h3>
              <p class="plan-desc">{{ plan.description }}</p>

              <div class="plan-price-row">
                <strong class="plan-price">{{ formatPrice(plan.amount) }}</strong>
                <span class="plan-per">
                  (하루 약 {{ Math.round(plan.amount / plan.grantDays).toLocaleString() }}원)
                </span>
              </div>

              <ul class="plan-perks">
                <li>AI 개념 역추적 RAG 튜터 무제한</li>
                <li>웹 연습장 · 사진 Vision 과정 채점 무제한</li>
                <li>AI 주간 메타인지 리포트 무제한</li>
                <li>프로필 <strong>PRO 배지</strong> &amp; 스페셜 성취 뱃지</li>
              </ul>

              <button type="button" class="btn plan-btn" :class="plan.recommended ? 'btn-ai' : 'btn-primary'"
                :disabled="Boolean(payingPlanCode)" @click="handlePurchase(plan)">
                {{
                  payingPlanCode === plan.planCode
                    ? '토스 결제창 여는 중…'
                    : `${formatPrice(plan.amount)} 결제하기`
                }}
              </button>
            </article>
          </div>
        </section>

        <!-- 섹션 B: 영구 보관 AI 크레딧 충전팩 -->
        <section class="plan-section">
          <div class="sec-head">
            <h2>🪙 유효기간 없는 AI 크레딧 충전팩</h2>
            <span>매일 무료 5회를 먼저 쓰고 초과 시 차감 · 공식 챌린지 달성 시 무료 AI 크레딧 보상 지급!</span>
          </div>

          <div class="credit-grid">
            <article v-for="plan in creditPlans" :key="plan.planCode" class="card credit-card"
              :class="{ 'is-recommended': highlightPlan === plan.planCode }">
              <div class="credit-info">
                <div class="plan-top">
                  <span class="plan-badge">{{ plan.badge }}</span>
                  <span class="plan-unit">총 {{ plan.grantCredits }}회</span>
                </div>
                <h3 class="plan-name">{{ plan.name }}</h3>
                <p class="plan-desc">{{ plan.description }}</p>
              </div>

              <div class="credit-action">
                <div class="plan-price-row">
                  <strong class="plan-price">{{ formatPrice(plan.amount) }}</strong>
                  <span class="plan-per">
                    (회당 {{ Math.round(plan.amount / plan.grantCredits) }}원)
                  </span>
                </div>
                <button type="button" class="btn btn-secondary credit-btn" :disabled="Boolean(payingPlanCode)"
                  @click="handlePurchase(plan)">
                  {{
                    payingPlanCode === plan.planCode
                      ? '결제창 여는 중…'
                      : `${plan.grantCredits}크레딧 충전`
                  }}
                </button>
              </div>
            </article>
          </div>
        </section>

        <!-- 무료 vs PRO 비교 안내 -->
        <article class="card compare-card">
          <h3 class="compare-title">Basic(무료) vs PRO 한눈에 비교</h3>
          <div class="compare-table-wrap">
            <table class="compare-table">
              <thead>
                <tr>
                  <th>기능</th>
                  <th>Basic (무료)</th>
                  <th class="col-pro">PRO 패스</th>
                </tr>
              </thead>
              <tbody>
                <tr>
                  <td>문제은행 1,951문항 · 3분 진단 · 개념 트레일 · 지식 그래프</td>
                  <td>무제한 무료</td>
                  <td class="col-pro">무제한 무료</td>
                </tr>
                <tr>
                  <td>오답 클리닉 · 쌍둥이 졸업 인증 · 오답 시험지 A4 PDF</td>
                  <td>무제한 무료</td>
                  <td class="col-pro">무제한 무료</td>
                </tr>
                <tr>
                  <td>AI 튜터 · 손글씨 Vision 채점 · AI 주간 리포트</td>
                  <td>매일 5회 무료 (+크레딧 사용 가능)</td>
                  <td class="col-pro"><strong>무제한 이용</strong></td>
                </tr>
                <tr>
                  <td>헤더 PRO 배지 · 스페셜 성취 뱃지(Re:Solve PRO)</td>
                  <td>-</td>
                  <td class="col-pro"><strong>즉시 지급</strong></td>
                </tr>
              </tbody>
            </table>
          </div>
          <p class="test-note">
            ※ 현재 토스페이먼츠 <strong>테스트 결제 모드</strong>로 연동되어 실제 금액은 청구되지 않습니다.
            결제 후 영수증 조회와 즉시 결제 취소(환불)까지 테스트할 수 있습니다.
          </p>
        </article>
      </template>
    </template>

    <!-- TAB 2: 결제 내역 & 영수증 & 환불 -->
    <article v-else class="card orders-card">
      <h2 class="orders-title">내 결제 · 환불 내역</h2>

      <div v-if="loadingOrders" class="skeleton" style="height: 110px"></div>

      <div v-else-if="orders.length === 0" class="empty-orders">
        <p>아직 결제 내역이 없습니다.</p>
        <button type="button" class="btn btn-primary btn-sm" @click="switchTab('plans')">
          요금제 둘러보기
        </button>
      </div>

      <ul v-else class="order-list">
        <li v-for="order in orders" :key="order.orderId" class="order-item">
          <div class="order-main">
            <div class="order-top">
              <span class="order-status" :class="{
                'os-done': order.status === 'DONE',
                'os-cancel': order.status === 'CANCELED',
                'os-fail': order.status === 'FAILED',
              }">
                {{ statusLabel(order.status) }}
              </span>
              <strong class="order-name">{{ order.orderName }}</strong>
              <span class="order-method">{{ order.method || '토스페이먼츠' }}</span>
            </div>
            <p class="order-meta">
              주문번호 {{ order.orderId }} ·
              {{ formatDateTime(order.approvedAt || order.createdAt) }}
              <template v-if="order.canceledAt">
                · 취소시각 {{ formatDateTime(order.canceledAt) }}
              </template>
            </p>
          </div>

          <div class="order-right">
            <strong class="order-amount">{{ formatPrice(order.amount) }}</strong>
            <div class="order-actions">
              <a v-if="order.receiptUrl" :href="order.receiptUrl" target="_blank" rel="noopener noreferrer"
                class="btn btn-secondary btn-sm">
                영수증 ↗
              </a>
              <button v-if="order.cancelable" type="button" class="btn btn-danger btn-sm"
                :disabled="cancelingOrderId === order.orderId" @click="handleCancelOrder(order)">
                {{ cancelingOrderId === order.orderId ? '취소 중…' : '결제 취소' }}
              </button>
            </div>
          </div>
        </li>
      </ul>
    </article>

    <div class="back-foot">
      <RouterLink :to="{ name: 'problems' }" class="text-link">← 문제은행으로 돌아가기</RouterLink>
    </div>
  </section>
</template>

<style scoped>
.pricing-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.page-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-ai, #6d28d9);
  margin-bottom: 4px;
}

.page-sub {
  margin: 0;
  font-size: 14.5px;
  color: var(--color-text-sub);
  line-height: 1.6;
}

.status-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  border-color: var(--color-primary-border);
  background: linear-gradient(135deg, #ffffff 0%, #f5f8ff 100%);
}

.status-banner.is-pro {
  border-color: #c4b5fd;
  background: linear-gradient(135deg, #ffffff 0%, #f5f3ff 65%, #eff6ff 100%);
}

.status-badges {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}

.plan-pill {
  padding: 4px 11px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 800;
}

.pp-pro {
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
}

.pp-free {
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
}

.pro-dday {
  font-size: 12.5px;
  font-weight: 700;
  color: var(--color-ai, #6d28d9);
}

.status-copy {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.status-metrics {
  display: flex;
  gap: 10px;
}

.smetric {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 96px;
  padding: 10px 14px;
  border-radius: 12px;
  border: 1px solid var(--color-border);
  background: rgba(255, 255, 255, 0.9);
}

.sm-label {
  font-size: 11.5px;
  color: var(--color-text-sub);
  font-weight: 600;
}

.smetric strong {
  font-size: 17px;
  font-weight: 900;
  color: var(--color-primary);
}

.sub-tabs {
  display: flex;
  gap: 6px;
  border-bottom: 1.5px solid var(--color-border);
}

.stab {
  position: relative;
  padding: 10px 16px;
  border: none;
  background: transparent;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14.5px;
  font-weight: 700;
  cursor: pointer;
}

.stab.active {
  color: var(--color-primary);
}

.stab.active::after {
  content: '';
  position: absolute;
  left: 8px;
  right: 8px;
  bottom: -1.5px;
  height: 2.5px;
  border-radius: 999px;
  background: var(--color-primary);
}

.alert-info {
  padding: 12px 16px;
  border-radius: 12px;
  border: 1px solid var(--color-primary-border);
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 14px;
  font-weight: 600;
  margin: 0;
}

.plan-section {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.sec-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
}

.sec-head h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
}

.sec-head span {
  font-size: 13px;
  color: var(--color-text-sub);
}

.plan-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.plan-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  transition: transform 0.14s ease, box-shadow 0.14s ease;
}

.plan-card:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-md);
}

.plan-card.is-recommended,
.credit-card.is-recommended {
  border-color: #a78bfa;
  box-shadow: 0 12px 28px -12px rgba(109, 40, 217, 0.28);
  background: linear-gradient(180deg, #fbfaff 0%, #ffffff 48%);
}

.plan-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.plan-badge {
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 11.5px;
  font-weight: 800;
}

.pb-hot {
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
}

.plan-unit {
  font-size: 12px;
  font-weight: 700;
  color: var(--color-text-muted);
}

.plan-name {
  margin: 0;
  font-size: 17px;
  font-weight: 800;
}

.plan-desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.55;
  color: var(--color-text-sub);
}

.plan-price-row {
  display: flex;
  align-items: baseline;
  gap: 7px;
  flex-wrap: wrap;
}

.plan-price {
  font-size: 25px;
  font-weight: 900;
  letter-spacing: -0.02em;
  color: var(--color-text);
}

.plan-per {
  font-size: 12.5px;
  color: var(--color-text-muted);
}

.plan-perks {
  margin: 4px 0 8px;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.plan-perks li::before {
  content: '✓ ';
  color: var(--color-success);
  font-weight: 800;
}

.plan-btn {
  margin-top: auto;
  width: 100%;
}

.btn-ai {
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
}

.credit-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.credit-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.credit-info {
  flex: 1 1 220px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.credit-action {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.compare-title {
  margin: 0 0 12px;
  font-size: 16.5px;
  font-weight: 800;
}

.compare-table-wrap {
  overflow-x: auto;
}

.compare-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13.5px;
}

.compare-table th,
.compare-table td {
  padding: 11px 12px;
  border-bottom: 1px solid var(--color-border);
  text-align: left;
}

.compare-table th {
  font-weight: 800;
  color: var(--color-text-sub);
  background: var(--color-bg);
}

.col-pro {
  background: #faf5ff;
  color: var(--color-ai, #6d28d9);
}

.test-note {
  margin: 14px 0 0;
  font-size: 12.5px;
  color: var(--color-text-muted);
}

.orders-title {
  margin: 0 0 14px;
  font-size: 17.5px;
  font-weight: 800;
}

.empty-orders {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 28px 16px;
  color: var(--color-text-sub);
}

.order-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.order-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  padding: 15px 16px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: #fafcff;
}

.order-top {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 4px;
}

.order-status {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 800;
}

.os-done {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.os-cancel {
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
}

.os-fail {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.order-name {
  font-size: 15px;
}

.order-method {
  font-size: 12px;
  color: var(--color-text-muted);
}

.order-meta {
  margin: 0;
  font-size: 12.5px;
  color: var(--color-text-sub);
}

.order-right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.order-amount {
  font-size: 16px;
  font-weight: 800;
}

.order-actions {
  display: flex;
  gap: 6px;
}

.btn-sm {
  min-height: 34px;
  padding: 0 12px;
  font-size: 12.5px;
}

@media (max-width: 960px) {
  .plan-grid {
    grid-template-columns: 1fr;
  }

  .credit-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .credit-action {
    width: 100%;
    align-items: stretch;
  }

  .credit-btn {
    width: 100%;
  }
}
</style>
