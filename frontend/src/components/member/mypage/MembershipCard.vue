<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { useMembershipStore } from '@/stores/membership'
import { formatDate } from '@/utils/date'

/**
 * 멤버십 · 결제 현황 (GET /api/payments/membership, stores/membership.js).
 * 응답: { planType: 'PRO'|'FREE', proActive, proExpiresAt, remainingProDays,
 *   dailyFreeLimit, dailyFreeUsed, dailyFreeRemaining, aiCredits, canUseAi }
 * 결제 취소 같은 동작은 여기서 하지 않고 요금제 화면으로 보낸다.
 */
const membership = useMembershipStore()
const status = computed(() => membership.status)

const loading = ref(false)
const failed = ref(false)

// 스토어의 fetchStatus 는 실패하면 오류 대신 null 을 돌려준다.
async function load() {
  loading.value = true
  failed.value = false
  const data = await membership.fetchStatus()
  failed.value = !data
  loading.value = false
}

onMounted(load)
</script>

<template>
  <div class="card">
    <h2 class="section-title">멤버십 · 결제</h2>

    <p v-if="loading && !status" class="state-text" role="status">멤버십 정보를 불러오는 중…</p>

    <div v-else-if="failed && !status" class="state-row" role="alert">
      <p>멤버십 정보를 불러오지 못했어요.</p>
      <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
    </div>

    <template v-else-if="status">
      <p v-if="failed" class="alert alert-error refresh-warning" role="alert">
        최신 멤버십 정보를 불러오지 못해 이전에 받은 정보를 보여 주고 있어요.
        <button type="button" class="btn-link" @click="load">다시 시도</button>
      </p>

      <div class="plan-row">
        <span class="plan-badge" :class="{ pro: status.proActive }">
          {{ status.proActive ? 'PRO' : 'FREE' }}
        </span>
        <p class="plan-desc">
          <template v-if="status.proActive">
            Re:Solve PRO 이용 중 · {{ formatDate(status.proExpiresAt) }}까지 (D-{{
              status.remainingProDays
            }})
          </template>
          <template v-else>무료 요금제를 쓰고 있어요.</template>
        </p>
      </div>

      <dl class="stats">
        <div v-if="!status.proActive">
          <dt>오늘 무료 AI</dt>
          <dd>{{ status.dailyFreeRemaining }} / {{ status.dailyFreeLimit }}회 남음</dd>
        </div>
        <div v-else>
          <dt>AI 사용</dt>
          <dd>무제한</dd>
        </div>
        <div>
          <dt>보유 크레딧</dt>
          <dd>{{ status.aiCredits }}회</dd>
        </div>
      </dl>

      <div class="actions">
        <RouterLink
          v-if="status.proActive"
          :to="{ name: 'pricing', query: { tab: 'orders' } }"
          class="btn btn-secondary"
        >
          결제 내역 보기
        </RouterLink>
        <RouterLink v-else :to="{ name: 'pricing' }" class="btn btn-primary"
          >요금제 보기</RouterLink
        >
      </div>
    </template>
  </div>
</template>

<style scoped>
.section-title {
  font-size: 17px;
  margin-bottom: 16px;
}

.state-text {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
}

.state-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: var(--color-text-sub);
  font-size: 14px;
}

.state-row p {
  margin: 0;
}

.refresh-warning {
  margin-bottom: 12px;
}

.plan-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.plan-badge {
  flex-shrink: 0;
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 800;
  letter-spacing: 0.04em;
}

.plan-badge.pro {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.plan-desc {
  margin: 0;
  font-size: 14px;
}

.stats {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  margin: 16px 0;
}

.stats dt {
  font-size: 13px;
  color: var(--color-text-sub);
}

.stats dd {
  margin: 2px 0 0;
  font-weight: 700;
}

.actions {
  display: flex;
  justify-content: flex-end;
}
</style>
