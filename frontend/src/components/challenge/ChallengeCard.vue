<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import GoalTypeBadge from './GoalTypeBadge.vue'
import ChallengeProgressBar from './ChallengeProgressBar.vue'
import ChallengeTierBadge from './ChallengeTierBadge.vue'
import {
  DISPLAY_STATUS,
  PHASE_LABEL,
  categoryLabel,
  dDayText,
  formatPeriod,
  goalSummary,
} from '@/utils/challenge'

/**
 * 챌린지 목록 카드. preview 면 링크 없이 그린다 (개설 폼 미리보기).
 * challenge: ChallengeSummary (api/challenge.js)
 */
const props = defineProps({
  challenge: { type: Object, required: true },
  preview: { type: Boolean, default: false },
})

const mine = computed(() => props.challenge.myParticipation)
const status = computed(() => (mine.value ? DISPLAY_STATUS[mine.value.displayStatus] : null))
const participantText = computed(() => {
  const { participantCount, maxParticipants } = props.challenge
  return maxParticipants ? `${participantCount}/${maxParticipants}명` : `${participantCount}명`
})
</script>

<template>
  <component
    :is="preview ? 'div' : RouterLink"
    :to="
      preview
        ? undefined
        : { name: 'challenge-detail', params: { challengeId: challenge.challengeId } }
    "
    class="challenge-card"
    :class="{ official: challenge.official, preview }"
  >
    <div class="card-top">
      <span v-if="challenge.official" class="official-badge">★ 공식</span>
      <GoalTypeBadge :goal-type="challenge.goalType" />
      <span v-if="status" class="status-badge" :class="`tone-${status.tone}`">
        {{ status.label }}
      </span>
      <ChallengeTierBadge v-if="mine" :tier="mine.tier" compact />
      <span class="dday" :class="`phase-${challenge.status}`">{{ dDayText(challenge) }}</span>
    </div>

    <h3 class="card-title">{{ challenge.title || '챌린지 제목' }}</h3>

    <p class="card-goal">
      {{ categoryLabel(challenge.category) }} · {{ goalSummary(challenge) }}
    </p>

    <p class="card-meta">
      <span>{{ formatPeriod(challenge.startDate, challenge.endDate) }}</span>
      <span>{{ PHASE_LABEL[challenge.status] }}</span>
      <span>참여 {{ participantText }}</span>
    </p>

    <ChallengeProgressBar
      v-if="mine"
      class="card-progress"
      label="내 진행"
      compact
      :current="mine.currentCount"
      :target="challenge.targetCount"
      :rate="Number(mine.progressRate)"
      :completed="mine.displayStatus === 'COMPLETED'"
    />
  </component>
</template>

<style scoped>
.challenge-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
  padding: 18px;
  color: inherit;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  box-shadow: var(--shadow-xs);
  transition:
    border-color 0.15s ease,
    box-shadow 0.15s ease;
}

a.challenge-card:hover {
  border-color: var(--color-primary-border);
  box-shadow: var(--shadow-sm);
}

.challenge-card.official {
  border-color: var(--color-primary-border);
  background: linear-gradient(180deg, var(--color-primary-soft), var(--color-surface) 70%);
}

.card-top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.official-badge,
.status-badge {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 9px;
  font-size: 12px;
  font-weight: 700;
  border-radius: 999px;
}

.official-badge {
  color: #fff;
  background: var(--color-primary);
}

.tone-primary {
  color: var(--color-primary);
  background: var(--color-primary-soft);
}

.tone-success {
  color: var(--color-success);
  background: var(--color-success-bg);
}

.tone-muted {
  color: var(--color-text-sub);
  background: var(--color-surface-subtle);
}

.dday {
  margin-left: auto;
  font-size: 13px;
  font-weight: 700;
  color: var(--color-primary);
}

.dday.phase-upcoming {
  color: var(--color-warn);
}

.dday.phase-ended {
  color: var(--color-text-muted);
}

.card-title {
  margin: 0;
  overflow: hidden;
  display: -webkit-box;
  font-size: 17px;
  line-height: 1.4;
  word-break: keep-all;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.card-goal {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.card-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin: 0;
  font-size: 13px;
  color: var(--color-text-muted);
}

.card-progress {
  margin-top: 4px;
}
</style>
