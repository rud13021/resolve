<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getPaymentPlans } from '@/api/payment'
import { useMembershipStore } from '@/stores/membership'

const router = useRouter()
const membership = useMembershipStore()

// 어떤 상품을 보여 줄지만 화면이 정하고, 이름 · 가격 · 설명은 서버 값을 쓴다
const QUICK_PLAN_CODES = ['PRO_30D', 'PASS_7D', 'CREDIT_15']
const plans = ref([])

const quickPlans = computed(() =>
  QUICK_PLAN_CODES.map((code) => plans.value.find((p) => p.planCode === code)).filter(Boolean),
)

watch(
  () => membership.upgradeModalOpen,
  async (open) => {
    if (!open || plans.value.length > 0) return
    try {
      const { data } = await getPaymentPlans()
      plans.value = data ?? []
    } catch {
      plans.value = [] // 못 받아도 아래 "전체 요금제 보기" 버튼으로 이동할 수 있다
    }
  },
)

function goPricing(planCode = '') {
  membership.closeUpgradeModal()
  router.push({
    name: 'pricing',
    query: planCode ? { highlight: planCode } : {},
  })
}
</script>

<template>
  <Teleport to="body">
    <Transition name="fade">
      <div v-if="membership.upgradeModalOpen" class="upgrade-backdrop" role="dialog" aria-modal="true"
        aria-labelledby="upgrade-modal-title" @click.self="membership.closeUpgradeModal">
        <div class="upgrade-modal">
          <button type="button" class="close-btn" aria-label="닫기" @click="membership.closeUpgradeModal">
            ✕
          </button>

          <span class="modal-kicker">AI COACHING LIMIT</span>
          <h2 id="upgrade-modal-title" class="modal-title">
            오늘의 무료 AI 코칭을 모두 사용했어요
          </h2>
          <p class="modal-desc">{{ membership.upgradeReason }}</p>

          <div v-if="quickPlans.length > 0" class="quick-options">
            <button v-for="plan in quickPlans" :key="plan.planCode" type="button" class="opt-card"
              :class="{ 'opt-featured': plan.recommended }" @click="goPricing(plan.planCode)">
              <span class="opt-badge" :class="{ 'opt-badge-sub': !plan.recommended }">{{ plan.badge }}</span>
              <strong>{{ plan.name }}</strong>
              <span class="opt-price">{{ Number(plan.amount).toLocaleString() }}원</span>
              <span class="opt-sub">{{ plan.description }}</span>
            </button>
          </div>

          <div class="modal-foot">
            <button type="button" class="btn btn-secondary" @click="membership.closeUpgradeModal">
              내일 다시 무료로 쓰기
            </button>
            <button type="button" class="btn btn-ai" @click="goPricing()">
              전체 요금제 보기 →
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.upgrade-backdrop {
  position: fixed;
  inset: 0;
  z-index: 100;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  background: rgba(15, 23, 42, 0.56);
  backdrop-filter: blur(4px);
}

.upgrade-modal {
  position: relative;
  width: 100%;
  max-width: 520px;
  padding: 26px 24px 22px;
  border-radius: 20px;
  background: #ffffff;
  border: 1px solid #ddd6fe;
  box-shadow: 0 24px 48px -12px rgba(15, 23, 42, 0.28);
}

.close-btn {
  position: absolute;
  top: 14px;
  right: 14px;
  width: 34px;
  height: 34px;
  border: 1px solid var(--color-border);
  border-radius: 50%;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font-size: 14px;
  cursor: pointer;
}

.modal-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-ai, #6d28d9);
  margin-bottom: 6px;
}

.modal-title {
  margin: 0 0 8px;
  font-size: 20px;
  font-weight: 900;
  letter-spacing: -0.02em;
}

.modal-desc {
  margin: 0 0 18px;
  font-size: 14px;
  line-height: 1.6;
  color: var(--color-text-sub);
}

.quick-options {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 18px;
}

.opt-card {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  width: 100%;
  padding: 14px 16px;
  border: 1.5px solid var(--color-border);
  border-radius: 14px;
  background: #fafcff;
  color: var(--color-text);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.14s ease, transform 0.12s ease, box-shadow 0.14s ease;
}

.opt-card:hover {
  border-color: var(--color-ai, #6d28d9);
  transform: translateY(-1px);
  box-shadow: var(--shadow-sm);
}

.opt-featured {
  border-color: #a78bfa;
  background: linear-gradient(135deg, #f5f3ff 0%, #eff6ff 100%);
}

.opt-badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
  font-size: 11px;
  font-weight: 800;
}

.opt-badge-sub {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.opt-card strong {
  font-size: 15px;
  font-weight: 800;
  margin-top: 2px;
}

.opt-price {
  font-size: 16px;
  font-weight: 900;
  color: var(--color-ai, #6d28d9);
}

.opt-sub {
  font-size: 12.5px;
  color: var(--color-text-sub);
}

.modal-foot {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  flex-wrap: wrap;
}

.btn-ai {
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.18s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
