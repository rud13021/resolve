<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { confirmPayment } from '@/api/payment'
import { useMembershipStore } from '@/stores/membership'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'

const route = useRoute()
const membership = useMembershipStore()

const confirming = ref(true)
const errorMessage = ref('')
const unknown = ref(false) // 응답을 못 받아 결제 결과를 모르는 상태
const result = ref(null)

async function confirm() {
  const paymentKey = String(route.query.paymentKey || '').trim()
  const orderId = String(route.query.orderId || '').trim()
  const amount = Number(route.query.amount || 0)

  confirming.value = true
  errorMessage.value = ''
  unknown.value = false
  try {
    if (!paymentKey || !orderId || !amount) {
      errorMessage.value = '결제 승인 정보가 올바르지 않습니다. 요금제 페이지에서 다시 시도해 주세요.'
      return
    }
    const { data } = await confirmPayment({ paymentKey, orderId, amount })
    result.value = data
    if (data?.membership) {
      membership.setStatus(data.membership)
    }
  } catch (error) {
    // 응답이 아예 없거나(타임아웃·네트워크 끊김), 서버가 토스의 응답을 못 받은 경우(504)
    unknown.value = !error.response || error.response.status === 504
    errorMessage.value = unknown.value
      ? '응답이 늦어 결제 결과를 아직 확인하지 못했습니다. 새로 결제하지 말고 결과를 다시 확인해 주세요.'
      : getErrorMessage(error, '결제 승인 확인에 실패했습니다. 결제 내역을 확인해 주세요.')
  } finally {
    confirming.value = false
  }
}

onMounted(confirm)
</script>

<template>
  <section class="pay-result-page">
    <article v-if="confirming" class="card result-box">
      <span class="spinner" aria-hidden="true"></span>
      <h1>결제를 안전하게 승인하고 있어요…</h1>
      <p>서버에서 주문 금액을 검증하고 멤버십 혜택을 지급하는 중입니다.</p>
    </article>

    <article v-else-if="errorMessage" class="card result-box is-error">
      <span class="icon-circle ic-err">!</span>
      <h1>{{ unknown ? '결제 결과를 확인하지 못했습니다' : '결제 승인에 실패했습니다' }}</h1>
      <p>{{ errorMessage }}</p>
      <div class="btn-row">
        <button v-if="unknown" type="button" class="btn btn-primary" @click="confirm">
          결과 다시 확인
        </button>
        <RouterLink v-else :to="{ name: 'pricing' }" class="btn btn-primary">요금제로 돌아가기</RouterLink>
      </div>
    </article>

    <article v-else-if="result" class="card result-box is-ok">
      <span class="icon-circle ic-ok">✓</span>
      <span class="kicker">PAYMENT APPROVED</span>
      <h1>결제가 완료되었습니다!</h1>
      <p class="benefit-copy">
        <template v-if="result.order.grantedDays > 0">
          <strong>Re:Solve PRO 배지</strong>가 활성화되었으며,
          <strong>{{ result.order.grantedDays }}일간 모든 AI 코칭을 무제한</strong>으로 이용할 수 있습니다.
        </template>
        <template v-else>
          <strong>AI 정밀 첨삭 {{ result.order.grantedCredit }}크레딧</strong>이 즉시 충전되었습니다.
        </template>
      </p>

      <dl class="receipt-grid">
        <div>
          <dt>상품명</dt>
          <dd>{{ result.order.orderName }}</dd>
        </div>
        <div>
          <dt>결제 금액</dt>
          <dd>{{ Number(result.order.amount).toLocaleString() }}원</dd>
        </div>
        <div>
          <dt>결제 수단</dt>
          <dd>{{ result.order.method || '토스페이먼츠' }}</dd>
        </div>
        <div>
          <dt>승인 시각</dt>
          <dd>{{ formatDateTime(result.order.approvedAt) }}</dd>
        </div>
        <div>
          <dt>주문번호</dt>
          <dd class="mono">{{ result.order.orderId }}</dd>
        </div>
      </dl>

      <div class="btn-row">
        <a v-if="result.order.receiptUrl" :href="result.order.receiptUrl" target="_blank" rel="noopener noreferrer"
          class="btn btn-secondary">
          매출전표(영수증) 보기 ↗
        </a>
        <RouterLink :to="{ name: 'pricing', query: { tab: 'orders' } }" class="btn btn-secondary">
          결제 내역 보기
        </RouterLink>
        <RouterLink :to="{ name: 'problems' }" class="btn btn-primary">
          바로 AI 학습하러 가기 →
        </RouterLink>
      </div>
    </article>
  </section>
</template>

<style scoped>
.pay-result-page {
  max-width: 620px;
  margin: 28px auto;
}

.result-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 12px;
  padding: 36px 28px;
}

.result-box.is-ok {
  border-color: #a7f3d0;
  background: linear-gradient(180deg, #f0fdf7 0%, #ffffff 36%);
}

.result-box.is-error {
  border-color: #fecaca;
}

.kicker {
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-success);
}

.icon-circle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 58px;
  height: 58px;
  border-radius: 50%;
  font-size: 28px;
  font-weight: 900;
  color: #ffffff;
}

.ic-ok {
  background: var(--color-success);
}

.ic-err {
  background: var(--color-danger);
}

.result-box h1 {
  margin: 0;
  font-size: 22px;
  font-weight: 900;
}

.benefit-copy {
  margin: 0;
  font-size: 14.5px;
  line-height: 1.6;
  color: var(--color-text-sub);
}

.receipt-grid {
  width: 100%;
  margin: 8px 0 12px;
  padding: 16px 18px;
  border-radius: 14px;
  border: 1px solid var(--color-border);
  background: #ffffff;
  text-align: left;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.receipt-grid div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 13.5px;
}

.receipt-grid dt {
  color: var(--color-text-sub);
}

.receipt-grid dd {
  margin: 0;
  font-weight: 700;
  color: var(--color-text);
  text-align: right;
}

.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12.5px;
}

.btn-row {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  justify-content: center;
  margin-top: 6px;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.spinner {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 3.5px solid #ddd6fe;
  border-top-color: var(--color-ai, #6d28d9);
  animation: spin 0.85s linear infinite;
}
</style>
