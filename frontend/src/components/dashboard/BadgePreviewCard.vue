<script setup>
import { TIER_META } from '@/utils/badges'

defineProps({
  badgeSystem: { type: Object, required: true },
})

const emit = defineEmits(['open-all'])
</script>

<template>
  <article class="card preview-card">
    <div class="pv-head">
      <div class="pv-title-row">
        <h2 class="section-title">성취 뱃지</h2>
        <span class="count-pill">{{ badgeSystem.unlockedCount }}개</span>
      </div>
      <button type="button" class="more-btn" @click="emit('open-all')">
        전체 뱃지 보기 →
      </button>
    </div>

    <!-- 현재 칭호 · 레벨 미니 바 -->
    <div class="rank-box">
      <div class="rank-top">
        <span class="rank-lv">Lv.{{ badgeSystem.currentRank.level }}</span>
        <strong class="rank-name">{{ badgeSystem.currentRank.title }}</strong>
        <span class="rank-pts">{{ badgeSystem.totalPoints }}pt</span>
      </div>
      <div class="rank-track">
        <div class="rank-fill" :style="{ width: `${badgeSystem.rankProgressPct}%` }"></div>
      </div>
      <p class="rank-sub">
        <template v-if="badgeSystem.nextRank">
          다음 칭호 <strong>{{ badgeSystem.nextRank.title }}</strong>까지
          {{ Math.max(0, badgeSystem.nextRank.minPts - badgeSystem.totalPoints) }}pt
        </template>
        <template v-else>
          최고 칭호에 도달했습니다!
        </template>
      </p>
    </div>

    <!-- 대표 획득 메달 3x3 그리드 -->
    <div v-if="badgeSystem.showcaseBadges.length === 0" class="pv-empty">
      <p>아직 획득한 뱃지가 없습니다.</p>
      <span>첫 문제를 풀고 첫 메달을 열어보세요!</span>
    </div>

    <div v-else class="medal-grid">
      <button v-for="b in badgeSystem.showcaseBadges" :key="b.id" type="button" class="medal-cell"
        :title="`${b.title} (${TIER_META[b.tier]?.label}) — ${b.desc}`" @click="emit('open-all')">
        <span class="medal-orb" :class="`tier-${b.tier.toLowerCase()}`" aria-hidden="true">
          <span class="medal-icon">{{ b.icon }}</span>
          <span class="medal-dot" :class="`dot-${b.tier.toLowerCase()}`"></span>
        </span>
        <span class="medal-label">{{ b.shortTitle || b.title }}</span>
      </button>
    </div>

    <!-- 티어 보유 요약 -->
    <div class="tier-summary">
      <span class="tchip t-master">마스터 {{ badgeSystem.tierCounts.MASTER }}</span>
      <span class="tchip t-gold">골드 {{ badgeSystem.tierCounts.GOLD }}</span>
      <span class="tchip t-silver">실버 {{ badgeSystem.tierCounts.SILVER }}</span>
      <span class="tchip t-bronze">브론즈 {{ badgeSystem.tierCounts.BRONZE }}</span>
    </div>
  </article>
</template>

<style scoped>
.preview-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  height: 100%;
}

.pv-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.pv-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.section-title {
  margin: 0;
  font-size: 17.5px;
  font-weight: 800;
}

.count-pill {
  padding: 2px 9px;
  border-radius: 999px;
  background: var(--color-primary-soft, #eef2ff);
  color: var(--color-primary);
  font-size: 12px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}

.more-btn {
  border: none;
  background: transparent;
  padding: 4px 2px;
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  color: var(--color-text-sub);
  cursor: pointer;
}

.more-btn:hover {
  color: var(--color-primary);
}

.rank-box {
  padding: 12px 14px;
  border-radius: 12px;
  background: linear-gradient(135deg, #f8faff 0%, #f5f3ff 100%);
  border: 1px solid var(--color-primary-border, #c7d2fe);
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.rank-top {
  display: flex;
  align-items: center;
  gap: 7px;
}

.rank-lv {
  padding: 2px 7px;
  border-radius: 6px;
  background: var(--color-primary);
  color: #ffffff;
  font-size: 11px;
  font-weight: 800;
}

.rank-name {
  font-size: 14px;
  font-weight: 800;
  color: var(--color-text);
}

.rank-pts {
  margin-left: auto;
  font-size: 12.5px;
  font-weight: 800;
  color: var(--color-ai, #6d28d9);
  font-variant-numeric: tabular-nums;
}

.rank-track {
  height: 6px;
  border-radius: 999px;
  background: rgba(99, 102, 241, 0.16);
  overflow: hidden;
}

.rank-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2f54eb 0%, #6d28d9 100%);
  transition: width 0.3s ease;
}

.rank-sub {
  margin: 0;
  font-size: 11.5px;
  color: var(--color-text-sub);
}

.pv-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  text-align: center;
  padding: 24px 12px;
  color: var(--color-text-sub);
  font-size: 13px;
}

.pv-empty p {
  margin: 0 0 4px;
  font-weight: 700;
  color: var(--color-text);
}

.medal-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px 8px;
  padding: 4px 0;
}

.medal-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  padding: 4px 2px;
  border-radius: 10px;
  cursor: pointer;
  font: inherit;
  transition: transform 0.14s ease, background-color 0.14s ease;
}

.medal-cell:hover {
  transform: translateY(-2px);
  background: var(--color-bg);
}

.medal-orb {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 52px;
  height: 52px;
  border-radius: 50%;
  border: 2px solid transparent;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.06);
}

.tier-master {
  background: linear-gradient(145deg, #f3e8ff 0%, #e0e7ff 100%);
  border-color: #a78bfa;
}

.tier-gold {
  background: linear-gradient(145deg, #fef9c3 0%, #fde68a 100%);
  border-color: #f59e0b;
}

.tier-silver {
  background: linear-gradient(145deg, #f1f5f9 0%, #e2e8f0 100%);
  border-color: #94a3b8;
}

.tier-bronze {
  background: linear-gradient(145deg, #ffedd5 0%, #fed7aa 100%);
  border-color: #fb923c;
}

.medal-icon {
  font-size: 22px;
  line-height: 1;
}

.medal-dot {
  position: absolute;
  right: 0;
  bottom: 0;
  width: 12px;
  height: 12px;
  border-radius: 50%;
  border: 2px solid #ffffff;
}

.dot-master {
  background: #7c3aed;
}

.dot-gold {
  background: #d97706;
}

.dot-silver {
  background: #64748b;
}

.dot-bronze {
  background: #ea580c;
}

.medal-label {
  width: 100%;
  font-size: 11.5px;
  font-weight: 700;
  color: var(--color-text);
  text-align: center;
  line-height: 1.25;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tier-summary {
  margin-top: auto;
  padding-top: 10px;
  border-top: 1px solid var(--color-border);
  display: flex;
  justify-content: space-between;
  gap: 6px;
  flex-wrap: wrap;
}

.tchip {
  padding: 3px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.t-master {
  background: #f3e8ff;
  color: #6d28d9;
}

.t-gold {
  background: #fef3c7;
  color: #b45309;
}

.t-silver {
  background: #f1f5f9;
  color: #475569;
}

.t-bronze {
  background: #ffedd5;
  color: #c2410c;
}
</style>
