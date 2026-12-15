<script setup>
import WriterLink from '@/components/board/WriterLink.vue'
import FollowRelationBadge from '@/components/member/FollowRelationBadge.vue'
import ChallengeProgressBar from './ChallengeProgressBar.vue'
import ChallengeTierBadge from './ChallengeTierBadge.vue'

/**
 * 참여자 랭킹 (상위 50명, 취소 · 탈퇴 회원은 서버가 뺀다). 내 행은 강조한다.
 * ranking: [{ rank, member: { memberId, nickname, withdrawn }, currentCount, progressRate,
 *   displayStatus, completedAt, followedByMe, followsMe, tier }]
 */
defineProps({
  ranking: { type: Array, required: true },
  targetCount: { type: Number, required: true },
  myMemberId: { type: Number, default: null },
})
</script>

<template>
  <p v-if="ranking.length === 0" class="empty">아직 참여자가 없어요.</p>
  <ol v-else class="ranking">
    <li
      v-for="row in ranking"
      :key="row.member.memberId"
      class="rank-row"
      :class="{ me: row.member.memberId === myMemberId }"
    >
      <span class="rank" :class="{ top: row.rank <= 3 }">{{ row.rank }}</span>
      <div class="who">
        <div class="name-line">
          <WriterLink :writer="row.member" />
          <span v-if="row.member.memberId === myMemberId" class="me-tag">나</span>
          <FollowRelationBadge :followed-by-me="row.followedByMe" :follows-me="row.followsMe" />
          <ChallengeTierBadge v-if="row.displayStatus !== 'COMPLETED'" :tier="row.tier" compact />
          <span v-if="row.displayStatus === 'COMPLETED'" class="done-tag">완주 👑</span>
        </div>
        <ChallengeProgressBar
          compact
          :current="row.currentCount"
          :target="targetCount"
          :rate="Number(row.progressRate)"
          :completed="row.displayStatus === 'COMPLETED'"
        />
      </div>
    </li>
  </ol>
</template>

<style scoped>
.empty {
  margin: 0;
  padding: 24px 0;
  text-align: center;
  color: var(--color-text-sub);
}

.ranking {
  margin: 0;
  padding: 0;
  list-style: none;
}

.rank-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 8px;
  border-radius: var(--radius-sm);
}

.rank-row + .rank-row {
  border-top: 1px solid var(--color-border);
}

.rank-row.me {
  background: var(--color-primary-soft);
}

.rank {
  flex: none;
  width: 28px;
  font-size: 16px;
  font-weight: 800;
  text-align: center;
  color: var(--color-text-muted);
}

.rank.top {
  color: var(--color-primary);
}

.who {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.name-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  font-size: 14px;
}

.me-tag,
.done-tag {
  font-size: 12px;
  font-weight: 700;
}

.me-tag {
  padding: 1px 7px;
  color: #fff;
  background: var(--color-primary);
  border-radius: 999px;
}

.done-tag {
  color: var(--color-success);
}
</style>
