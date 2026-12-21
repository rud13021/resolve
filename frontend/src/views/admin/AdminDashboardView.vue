<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { getAdminRecentActivities, getAdminStatsSummary } from '@/api/admin'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminStatCard from '@/components/admin/AdminStatCard.vue'
import AdminSystemHealthCard from '@/components/admin/AdminSystemHealthCard.vue'
import AdminTrendChart from '@/components/admin/AdminTrendChart.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { ADMIN_TARGET_TYPES, actionOf, auditTargetLink, labelOf } from '@/constants/admin'
import { formatRelative } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/** 관리자 대시보드: 지표 카드 5개, 일별 추이(7 / 30일), 오늘의 할 일, 최근 활동(가입 · 관리자 활동 10건), 시스템 상태 */
const RANGES = [
  { value: 7, label: '7일' },
  { value: 30, label: '30일' },
]

const { pick, updateQuery } = useAdminQuery()
const days = computed(() => Number(pick('days', ['7', '30']) ?? 7))

const summary = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getAdminStatsSummary(days.value)
    summary.value = data
  } catch (error) {
    errorMessage.value = getAdminErrorMessage(error, '통계를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(days, load, { immediate: true })

/* ───── 최근 활동 ───── */
const activities = ref(null)
const activitiesError = ref('')

async function loadActivities() {
  activitiesError.value = ''
  try {
    const { data } = await getAdminRecentActivities(10)
    activities.value = data
  } catch (error) {
    activitiesError.value = getAdminErrorMessage(error, '최근 활동을 불러오지 못했어요.')
  }
}
loadActivities()

const activityLink = (item) =>
  item.type === 'SIGNUP'
    ? { name: 'admin-members', query: { detail: item.memberId } }
    : auditTargetLink({ targetType: item.targetType, targetId: item.targetId })

const series = (key) => (summary.value?.daily ?? []).map((d) => ({ date: d.date, value: d[key] }))

const cards = computed(() => {
  const s = summary.value
  return [
    {
      label: '전체 회원',
      value: s?.totalMembers ?? null,
      hint: s ? `활성 ${s.activeMembers.toLocaleString()}명` : '',
      to: { name: 'admin-members' },
    },
    {
      label: '정지 회원',
      value: s?.suspendedMembers ?? null,
      tone: s?.suspendedMembers ? 'danger' : 'default',
      to: { name: 'admin-members', query: { status: 'SUSPENDED' } },
    },
    { label: '오늘 가입', value: s?.todayNewMembers ?? null },
    { label: '오늘 풀이 수', value: s?.todaySolvedCount ?? null },
    {
      label: '오늘 AI 사용',
      value: s?.todayAiCalls ?? null,
      hint: '저장된 코칭 · 채점 · 리포트',
      to: { name: 'admin-ai' },
    },
  ]
})

const todos = computed(() => {
  const s = summary.value
  return [
    {
      label: '처리할 신고',
      value: s?.pendingReports,
      to: { name: 'admin-reports' },
    },
    {
      label: '문제 오류 신고',
      value: s?.pendingProblemReports,
      to: { name: 'admin-problems', query: { tab: 'reports' } },
    },
    {
      label: '오늘 AI 호출 실패',
      value: s?.todayAiFailures,
      to: { name: 'admin-ai' },
    },
    {
      label: '정지 중인 회원',
      value: s?.suspendedMembers,
      to: { name: 'admin-members', query: { status: 'SUSPENDED' } },
    },
    {
      label: '숨긴 게시글',
      value: s?.hiddenBoards,
      to: { name: 'admin-boards', query: { hidden: 'true' } },
    },
    { label: '숨긴 댓글', value: s?.hiddenComments, to: null },
  ]
})
</script>

<template>
  <section class="dashboard">
    <p v-if="errorMessage" class="alert alert-error" role="alert">
      {{ errorMessage }}
      <button type="button" class="btn-link" @click="load">다시 시도</button>
    </p>

    <div class="stat-grid">
      <AdminStatCard
        v-for="card in cards"
        :key="card.label"
        v-bind="card"
        :loading="loading && !summary"
      />
    </div>

    <div class="dashboard-grid">
      <section class="card trend-card" aria-labelledby="trend-title">
        <header class="section-head">
          <h2 id="trend-title" class="section-title">추이</h2>
          <div class="range-tabs" role="tablist" aria-label="기간">
            <button
              v-for="range in RANGES"
              :key="range.value"
              type="button"
              role="tab"
              class="range-tab"
              :class="{ active: days === range.value }"
              :aria-selected="days === range.value"
              @click="
                updateQuery(
                  { days: range.value === 7 ? undefined : range.value },
                  { replace: true },
                )
              "
            >
              {{ range.label }}
            </button>
          </div>
        </header>
        <div v-if="loading && !summary" class="skeleton chart-skeleton" />
        <div v-else-if="summary" class="trend-list" :class="{ dimmed: loading }">
          <AdminTrendChart title="가입자" unit="명" :points="series('newMembers')" />
          <AdminTrendChart title="풀이 수" unit="건" :points="series('solvedCount')" />
          <AdminTrendChart title="AI 사용" unit="건" :points="series('aiCalls')" />
        </div>
        <p class="note">
          AI 사용은 저장된 코칭 · 채점 · 주간 리포트 수예요. 실패한 호출까지 센 값은 AI 모니터링에서
          볼 수 있어요.
        </p>
      </section>

      <div class="side-col">
        <section class="card" aria-labelledby="todo-title">
          <h2 id="todo-title" class="section-title">오늘의 할 일</h2>
          <ul class="todo-list">
            <li v-for="todo in todos" :key="todo.label">
              <component :is="todo.to ? 'RouterLink' : 'div'" :to="todo.to" class="todo-item">
                <span>{{ todo.label }}</span>
                <strong :class="{ zero: !todo.value }">{{ todo.value ?? '–' }}</strong>
              </component>
            </li>
          </ul>
        </section>

        <section class="card" aria-labelledby="feed-title">
          <header class="section-head">
            <h2 id="feed-title" class="section-title">최근 활동</h2>
            <RouterLink :to="{ name: 'admin-audit-logs' }" class="more-link"
              >활동 로그 →</RouterLink
            >
          </header>
          <p v-if="activitiesError" class="feed-state">
            {{ activitiesError }}
            <button type="button" class="btn-link" @click="loadActivities">다시 시도</button>
          </p>
          <div v-else-if="!activities" class="skeleton feed-skeleton" />
          <p v-else-if="!activities.length" class="feed-state">아직 활동이 없어요.</p>
          <ol v-else class="feed">
            <li v-for="(item, index) in activities" :key="index" class="feed-item">
              <component
                :is="activityLink(item) ? 'RouterLink' : 'div'"
                :to="activityLink(item)"
                class="feed-link"
              >
                <template v-if="item.type === 'SIGNUP'">
                  <AdminStatusBadge label="가입" tone="success" />
                  <span class="feed-text"
                    ><strong>{{ item.nickname }}</strong> 님이 가입했어요</span
                  >
                </template>
                <template v-else>
                  <AdminStatusBadge
                    :label="actionOf(item.actionType).label"
                    :tone="actionOf(item.actionType).tone"
                  />
                  <span class="feed-text">
                    <strong>{{ item.nickname ?? `관리자 #${item.memberId}` }}</strong> ·
                    {{ labelOf(ADMIN_TARGET_TYPES, item.targetType) }} #{{ item.targetId }}
                  </span>
                </template>
                <time class="feed-time" :datetime="item.occurredAt">
                  {{ formatRelative(item.occurredAt) }}
                </time>
              </component>
            </li>
          </ol>
        </section>
      </div>
    </div>

    <AdminSystemHealthCard />
  </section>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 20px;
  max-width: 1400px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(280px, 1fr);
  gap: 20px;
  align-items: start;
}

.side-col {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.section-title {
  margin: 0 0 12px;
  font-size: 16px;
}

.section-head .section-title {
  margin: 0;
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

.trend-list {
  display: flex;
  flex-direction: column;
  gap: 24px;
  transition: opacity 0.15s ease;
}

.trend-list.dimmed {
  opacity: 0.6;
}

.chart-skeleton {
  height: 480px;
}

.todo-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.todo-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  background: var(--color-surface-subtle);
  font-size: 14px;
}

a.todo-item:hover {
  background: var(--color-primary-soft);
}

.todo-item strong {
  font-size: 16px;
  font-variant-numeric: tabular-nums;
}

.todo-item strong.zero {
  color: var(--color-text-muted);
}

.more-link {
  color: var(--color-text-sub);
  font-size: 13px;
}

.more-link:hover {
  color: var(--color-primary);
}

.feed-state {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 13.5px;
}

.feed-skeleton {
  height: 240px;
}

.feed {
  display: flex;
  flex-direction: column;
  margin: 0;
  padding: 0;
  list-style: none;
}

.feed-item + .feed-item {
  border-top: 1px solid var(--color-border);
}

.feed-link {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 4px;
  font-size: 13.5px;
}

a.feed-link:hover .feed-text {
  color: var(--color-primary);
}

.feed-text {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.feed-time {
  flex-shrink: 0;
  color: var(--color-text-muted);
  font-size: 12px;
}

@media (max-width: 1279px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .dashboard-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
