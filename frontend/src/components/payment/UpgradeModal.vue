<script setup>
import { useRouter } from 'vue-router'
import { useMembershipStore } from '@/stores/membership'

const router = useRouter()
const membership = useMembershipStore()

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

          <div class="quick-options">
            <button type="button" class="opt-card opt-featured" @click="goPricing('PRO_30D')">
              <span class="opt-badge">가장 인기</span>
              <strong>Re:Solve Pro 30일 패스</strong>
              <span class="opt-price">5,900원</span>
              <span class="opt-sub">AI 튜터 · Vision 채점 · 주간 리포트 무제한 + PRO 배지</span>
            </button>

            <button type="button" class="opt-card" @click="goPricing('PASS_7D')">
              <span class="opt-badge opt-badge-sub">시험기간</span>
              <strong>7일 벼락치기 패스</strong>
              <span class="opt-price">2,900원</span>
              <span class="opt-sub">일주일간 AI 코칭 무제한</span>
            </button>

            <button type="button" class="opt-card" @click="goPricing('CREDIT_15')">
              <span class="opt-badge opt-badge-sub">영구 보관</span>
              <strong>AI 정밀 첨삭 15크레딧</strong>
              <span class="opt-price">1,900원</span>
              <span class="opt-sub">필요할 때마다 1회씩 차감</span>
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
