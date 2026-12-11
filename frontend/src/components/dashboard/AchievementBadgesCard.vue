<script setup>
import { computed, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { BADGE_CATEGORIES, TIER_META } from '@/utils/badges'

const props = defineProps({
  badgeSystem: { type: Object, required: true },
})

const activeCategory = ref('ALL')
const statusFilter = ref('all') // 'all' | 'unlocked' | 'locked'

const categoryCounts = computed(() => {
  const map = { ALL: props.badgeSystem.allBadges.length }
  for (const cat of BADGE_CATEGORIES) {
    if (cat.key === 'ALL') continue
    map[cat.key] = props.badgeSystem.allBadges.filter((b) => b.group === cat.key).length
  }
  return map
})

const filteredBadges = computed(() => {
  let list = props.badgeSystem.allBadges
  if (activeCategory.value !== 'ALL') {
    list = list.filter((b) => b.group === activeCategory.value)
  }
  if (statusFilter.value === 'unlocked') {
    list = list.filter((b) => b.unlocked)
  } else if (statusFilter.value === 'locked') {
    list = list.filter((b) => !b.unlocked)
  }

  // 획득 완료(높은 티어 우선) -> 도전 중(진행률 높은 순) 정렬
  return [...list].sort((a, b) => {
    if (a.unlocked !== b.unlocked) return a.unlocked ? -1 : 1
    if (a.unlocked) {
      return (TIER_META[b.tier]?.order || 0) - (TIER_META[a.tier]?.order || 0)
    }
    return (b.progressPct || 0) - (a.progressPct || 0)
  })
})
</script>

<template>
  <section class="badge-page">
    <!-- 상단 학습자 칭호 & 티어 요약 배너 -->
    <article class="card hero-card">
      <div class="hero-left">
        <span class="hero-kicker">ACHIEVEMENT &amp; MASTERY HALL</span>
        <div class="hero-title-row">
          <span class="level-badge">Lv.{{ badgeSystem.currentRank.level }}</span>
          <h2 class="hero-title">{{ badgeSystem.currentRank.title }}</h2>
        </div>
        <p class="hero-sub">
          총 <strong>{{ badgeSystem.unlockedCount }}</strong> / {{ badgeSystem.totalCount }}개 뱃지 획득 ·
          누적 <strong>{{ badgeSystem.totalPoints }}pt</strong>
          <template v-if="badgeSystem.nextRank">
            (다음 칭호 <strong>{{ badgeSystem.nextRank.title }}</strong>까지
            {{ Math.max(0, badgeSystem.nextRank.minPts - badgeSystem.totalPoints) }}pt)
          </template>
        </p>
        <div class="hero-track">
          <div class="hero-fill" :style="{ width: `${badgeSystem.rankProgressPct}%` }"></div>
        </div>
      </div>

      <div class="tier-cards">
        <div class="tier-stat t-master">
          <span class="ts-label">마스터</span>
          <strong>{{ badgeSystem.tierCounts.MASTER }}</strong>
          <span class="ts-pt">100pt</span>
        </div>
        <div class="tier-stat t-gold">
          <span class="ts-label">골드</span>
          <strong>{{ badgeSystem.tierCounts.GOLD }}</strong>
          <span class="ts-pt">50pt</span>
        </div>
        <div class="tier-stat t-silver">
          <span class="ts-label">실버</span>
          <strong>{{ badgeSystem.tierCounts.SILVER }}</strong>
          <span class="ts-pt">25pt</span>
        </div>
        <div class="tier-stat t-bronze">
          <span class="ts-label">브론즈</span>
          <strong>{{ badgeSystem.tierCounts.BRONZE }}</strong>
          <span class="ts-pt">10pt</span>
        </div>
      </div>
    </article>

    <!-- 카테고리 탭 & 상태 필터 -->
    <article class="card collection-card">
      <div class="filter-bar">
        <div class="cat-tabs" role="tablist" aria-label="뱃지 카테고리">
          <button v-for="cat in BADGE_CATEGORIES" :key="cat.key" type="button" class="cat-tab"
            :class="{ active: activeCategory === cat.key }" @click="activeCategory = cat.key">
            {{ cat.label }}
            <span class="cat-num">{{ categoryCounts[cat.key] || 0 }}</span>
          </button>
        </div>

        <div class="status-pills" role="tablist" aria-label="획득 상태 필터">
          <button v-for="tab in [
            { val: 'all', label: '전체' },
            { val: 'unlocked', label: '획득 완료' },
            { val: 'locked', label: '도전 중' },
          ]" :key="tab.val" type="button" class="spill" :class="{ active: statusFilter === tab.val }"
            @click="statusFilter = tab.val">
            {{ tab.label }}
          </button>
        </div>
      </div>

      <p v-if="activeCategory === 'DOMAIN'" class="domain-note">
        각 수학 영역 뱃지는 풀이 수와 개념 트레일 정복률에 따라
        <strong>브론즈 → 실버 → 골드 → 마스터</strong> 등급으로 자동 승급됩니다.
      </p>

      <p v-if="filteredBadges.length === 0" class="empty-sm">
        조건에 해당하는 뱃지가 없습니다.
      </p>

      <div v-else class="badge-grid">
        <div v-for="b in filteredBadges" :key="b.id" class="badge-item" :class="[
          `tier-card-${b.tier.toLowerCase()}`,
          { 'is-unlocked': b.unlocked, 'is-locked': !b.unlocked, 'is-maxed': b.unlocked && (!b.isDomain || b.tier === 'MASTER'), },
        ]">
          <div class="badge-top">
            <span class="badge-orb" :class="b.unlocked ? `orb-${b.tier.toLowerCase()}` : 'orb-locked'"
              aria-hidden="true">
              {{ b.icon }}
            </span>

            <div class="badge-chips">
              <span class="tier-pill" :class="`tp-${b.tier.toLowerCase()}`">
                {{ TIER_META[b.tier]?.label }}
              </span>
              <span class="state-pill" :class="b.unlocked ? 'state-ok' : 'state-lock'">
                {{ b.unlocked ? (b.isDomain ? '보유 중' : '획득 완료') : '도전 중' }}
              </span>
            </div>
          </div>

          <strong class="badge-title">{{ b.title }}</strong>
          <p class="badge-desc">{{ b.desc }}</p>

          <div class="badge-foot">
            <div class="prog-row">
              <span class="prog-text">{{ b.progressText }}</span>
              <span class="prog-pct">{{ b.progressPct }}%</span>
            </div>
            <div class="prog-track">
              <div class="prog-fill" :style="{ width: `${b.progressPct}%` }"></div>
            </div>

            <RouterLink v-if="(!b.unlocked || (b.isDomain && b.tier !== 'MASTER')) && b.to" :to="b.to"
              class="badge-cta">
              {{ b.cta }} →
            </RouterLink>
          </div>
        </div>
      </div>
    </article>
  </section>
</template>

<style scoped>
.badge-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.hero-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  flex-wrap: wrap;
  border-color: var(--color-primary-border, #c7d2fe);
  background: linear-gradient(135deg, #ffffff 0%, #f5f8ff 60%, #faf5ff 100%);
}

.hero-left {
  flex: 1 1 320px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.hero-kicker {
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-ai, #6d28d9);
}

.hero-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.level-badge {
  padding: 4px 10px;
  border-radius: 8px;
  background: var(--color-primary);
  color: #ffffff;
  font-size: 13px;
  font-weight: 800;
}

.hero-title {
  margin: 0;
  font-size: 22px;
  font-weight: 900;
  letter-spacing: -0.02em;
}

.hero-sub {
  margin: 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
}

.hero-track {
  max-width: 440px;
  height: 8px;
  border-radius: 999px;
  background: rgba(79, 70, 229, 0.14);
  overflow: hidden;
}

.hero-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2f54eb 0%, #6d28d9 100%);
  transition: width 0.3s ease;
}

.tier-cards {
  display: grid;
  grid-template-columns: repeat(4, minmax(74px, 1fr));
  gap: 8px;
}

.tier-stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 10px 12px;
  border-radius: 12px;
  border: 1px solid transparent;
}

.tier-stat strong {
  font-size: 20px;
  font-weight: 900;
  font-variant-numeric: tabular-nums;
}

.ts-label {
  font-size: 11.5px;
  font-weight: 700;
}

.ts-pt {
  font-size: 10.5px;
  opacity: 0.78;
}

.t-master {
  background: #f3e8ff;
  border-color: #ddd6fe;
  color: #6d28d9;
}

.t-gold {
  background: #fef3c7;
  border-color: #fde68a;
  color: #b45309;
}

.t-silver {
  background: #f1f5f9;
  border-color: #cbd5e1;
  color: #475569;
}

.t-bronze {
  background: #ffedd5;
  border-color: #fed7aa;
  color: #c2410c;
}

.collection-card {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.filter-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.cat-tabs {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.cat-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 36px;
  padding: 6px 13px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.cat-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
}

.cat-num {
  padding: 1px 6px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.08);
  font-size: 11px;
}

.cat-tab.active .cat-num {
  background: rgba(255, 255, 255, 0.24);
  color: #ffffff;
}

.status-pills {
  display: inline-flex;
  padding: 3px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: var(--color-bg);
}

.spill {
  border: none;
  background: transparent;
  padding: 5px 10px;
  border-radius: 7px;
  font: inherit;
  font-size: 12px;
  font-weight: 700;
  color: var(--color-text-sub);
  cursor: pointer;
}

.spill.active {
  background: var(--color-primary);
  color: #ffffff;
}

.domain-note {
  margin: 0;
  padding: 10px 14px;
  border-radius: 10px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
  font-size: 13px;
  color: var(--color-text-sub);
}

.empty-sm {
  margin: 12px 0;
  font-size: 14px;
  color: var(--color-text-sub);
  text-align: center;
}

.badge-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.badge-item {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 15px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: var(--color-bg);
  transition: transform 0.14s ease, box-shadow 0.14s ease;
}

.badge-item.is-unlocked {
  background: #ffffff;
  box-shadow: var(--shadow-xs);
}

.badge-item.is-unlocked:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-sm);
}

.badge-item.is-unlocked.tier-card-master {
  border-color: #c4b5fd;
  background: linear-gradient(180deg, #faf5ff 0%, #ffffff 100%);
}

.badge-item.is-unlocked.tier-card-gold {
  border-color: #fcd34d;
  background: linear-gradient(180deg, #fffbeb 0%, #ffffff 100%);
}

.badge-item.is-unlocked.tier-card-silver {
  border-color: #cbd5e1;
  background: linear-gradient(180deg, #f8fafc 0%, #ffffff 100%);
}

.badge-item.is-unlocked.tier-card-bronze {
  border-color: #fdba74;
  background: linear-gradient(180deg, #fff7ed 0%, #ffffff 100%);
}

.badge-item.is-locked {
  opacity: 0.86;
}

.badge-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.badge-orb {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  border-radius: 50%;
  border: 2px solid transparent;
  font-size: 20px;
}

.orb-master {
  background: linear-gradient(145deg, #f3e8ff 0%, #e0e7ff 100%);
  border-color: #a78bfa;
}

.orb-gold {
  background: linear-gradient(145deg, #fef9c3 0%, #fde68a 100%);
  border-color: #f59e0b;
}

.orb-silver {
  background: linear-gradient(145deg, #f1f5f9 0%, #e2e8f0 100%);
  border-color: #94a3b8;
}

.orb-bronze {
  background: linear-gradient(145deg, #ffedd5 0%, #fed7aa 100%);
  border-color: #fb923c;
}

.orb-locked {
  background: #f1f5f9;
  border-color: #e2e8f0;
  filter: grayscale(0.9);
  opacity: 0.7;
}

.badge-chips {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}

.tier-pill {
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 800;
}

.tp-master {
  background: #ede9fe;
  color: #6d28d9;
}

.tp-gold {
  background: #fef3c7;
  color: #b45309;
}

.tp-silver {
  background: #e2e8f0;
  color: #334155;
}

.tp-bronze {
  background: #ffedd5;
  color: #c2410c;
}

.state-pill {
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 700;
}

.state-ok {
  background: var(--color-success-bg, #ecfdf5);
  color: var(--color-success, #059669);
}

.state-lock {
  background: var(--color-surface-subtle, #f1f5f9);
  color: var(--color-text-muted);
}

.badge-title {
  font-size: 14.5px;
  font-weight: 800;
  color: var(--color-text);
}

.badge-desc {
  margin: 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--color-text-sub);
}

.badge-foot {
  margin-top: auto;
  padding-top: 6px;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.prog-row {
  display: flex;
  justify-content: space-between;
  gap: 6px;
  font-size: 11.5px;
  font-weight: 700;
  color: var(--color-text-sub);
  font-variant-numeric: tabular-nums;
}

.prog-track {
  height: 6px;
  border-radius: 999px;
  background: var(--color-surface-subtle, #e2e8f0);
  overflow: hidden;
}

.prog-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--color-primary);
  transition: width 0.25s ease;
}

.is-maxed .prog-fill {
  background: var(--color-success, #059669);
}

.badge-cta {
  margin-top: 2px;
  font-size: 12px;
  font-weight: 700;
  color: var(--color-primary);
  text-decoration: none;
}

.badge-cta:hover {
  text-decoration: underline;
}

@media (max-width: 1080px) {
  .badge-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .tier-cards {
    width: 100%;
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }

  .badge-grid {
    grid-template-columns: 1fr;
  }
}
</style>
