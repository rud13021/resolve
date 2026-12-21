<script setup>
import { computed, ref, watch } from 'vue'
import { getAdminAiFailures, getAdminAiStats } from '@/api/admin'
import AdminStatCard from '@/components/admin/AdminStatCard.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import AdminTrendChart from '@/components/admin/AdminTrendChart.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { AI_CALL_TYPES, AI_PROVIDERS, labelOf } from '@/constants/admin'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/**
 * AI 모니터링: 기간(7 / 30일) 지표 카드, 일별 호출 · 실패 추이, 유형별 표, 모델(폴백) 비율, 실패 로그.
 * 집계는 ai_call_log 기준이라 이 기록을 만든 뒤(011 마이그레이션)의 호출만 센다.
 */
const RANGES = [
  { value: 7, label: '7일' },
  { value: 30, label: '30일' },
]
const FAILURE_PAGE_SIZE = 10
/** 모델 비율 막대 색 (main.css 토큰, 색약 구분 확인: primary · warn · ai 순서) */
const PROVIDER_COLORS = {
  gms: 'var(--color-primary)',
  gateway: 'var(--color-warn)',
  gemini: 'var(--color-ai)',
  unknown: 'var(--color-text-muted)',
}

const { page, pick, updateQuery, changePage } = useAdminQuery()
const days = computed(() => Number(pick('days', ['7', '30']) ?? 7))
const callType = computed(() =>
  pick(
    'type',
    AI_CALL_TYPES.map((t) => t.value),
  ),
)

const stats = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function loadStats() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getAdminAiStats(days.value)
    stats.value = data
  } catch (error) {
    errorMessage.value = getAdminErrorMessage(error, 'AI 통계를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}
watch(days, loadStats, { immediate: true })

const failures = ref(null)
const failuresLoading = ref(true)
const failuresError = ref('')

async function loadFailures() {
  failuresLoading.value = true
  failuresError.value = ''
  try {
    const { data } = await getAdminAiFailures({
      callType: callType.value,
      page: page.value,
      size: FAILURE_PAGE_SIZE,
    })
    failures.value = data
  } catch (error) {
    failures.value = null
    failuresError.value = getAdminErrorMessage(error, '실패 기록을 불러오지 못했어요.')
  } finally {
    failuresLoading.value = false
  }
}
watch([callType, page], loadFailures, { immediate: true })

const formatMs = (ms) => {
  if (ms === null || ms === undefined) return '–'
  return ms >= 1000 ? `${(ms / 1000).toFixed(1)}초` : `${ms}ms`
}
const formatRate = (rate) => (rate === null || rate === undefined ? '–' : `${rate}%`)

const cards = computed(() => {
  const o = stats.value?.overall
  return [
    { label: '호출 수', value: o?.calls ?? null, hint: `최근 ${days.value}일` },
    {
      label: '실패율',
      value: o ? formatRate(o.failureRate) : null,
      hint: o ? `실패 ${o.failures.toLocaleString()}건` : '',
      tone: o?.failureRate >= 5 ? 'danger' : 'default',
    },
    { label: '평균 응답 시간', value: o ? formatMs(o.avgLatencyMs) : null, hint: '실패 포함' },
    {
      label: 'p95 응답 시간',
      value: o ? formatMs(o.p95LatencyMs) : null,
      hint: '95%가 이 시간 안',
    },
  ]
})

const series = (key) => (stats.value?.daily ?? []).map((d) => ({ date: d.date, value: d[key] }))

/** 성공 호출 중 provider(기본 / 폴백) 비율. 모델이 여럿이면 provider 로 합친다. */
const providers = computed(() => {
  const rows = stats.value?.providers ?? []
  const total = rows.reduce((sum, row) => sum + row.calls, 0)
  const grouped = new Map()
  rows.forEach((row) => grouped.set(row.provider, (grouped.get(row.provider) ?? 0) + row.calls))
  const order = AI_PROVIDERS.map((p) => p.value)
  const rank = (provider) => (order.includes(provider) ? order.indexOf(provider) : order.length)
  return [...grouped.entries()]
    .sort(([a], [b]) => rank(a) - rank(b))
    .map(([provider, calls]) => ({
      provider,
      label: labelOf(AI_PROVIDERS, provider),
      calls,
      ratio: total ? Math.round((calls / total) * 1000) / 10 : 0,
      color: PROVIDER_COLORS[provider] ?? PROVIDER_COLORS.unknown,
    }))
})
const fallbackRatio = computed(() => {
  const list = providers.value
  if (!list.length) return null
  const gms = list.find((p) => p.provider === 'gms')?.ratio ?? 0
  return Math.round((100 - gms) * 10) / 10
})

const TYPE_COLUMNS = [
  { key: 'callType', label: '유형' },
  { key: 'calls', label: '호출', align: 'right', nowrap: true },
  { key: 'failures', label: '실패', align: 'right', nowrap: true },
  { key: 'failureRate', label: '실패율', align: 'right', nowrap: true },
  { key: 'avgLatencyMs', label: '평균', align: 'right', nowrap: true },
  { key: 'p95LatencyMs', label: 'p95', align: 'right', nowrap: true },
]

const FAILURE_COLUMNS = [
  { key: 'calledAt', label: '시각', width: '170px', nowrap: true },
  { key: 'callType', label: '유형', width: '120px', nowrap: true },
  { key: 'usedModel', label: '모델', width: '180px' },
  { key: 'latencyMs', label: '응답 시간', align: 'right', width: '96px', nowrap: true },
  { key: 'errorMessage', label: '오류' },
]

function setRange(value) {
  updateQuery({ days: value === 7 ? undefined : value }, { replace: true })
}
function setType(value) {
  updateQuery({ type: value || undefined, page: undefined })
}
</script>

<template>
  <section class="ai-page">
    <div class="page-head">
      <p class="lead">
        AI 서버 호출을 성공 · 실패 모두 기록해요. 요청 · 응답 내용은 남기지 않아요.
      </p>
      <div class="range-tabs" role="tablist" aria-label="기간">
        <button
          v-for="range in RANGES"
          :key="range.value"
          type="button"
          role="tab"
          class="range-tab"
          :class="{ active: days === range.value }"
          :aria-selected="days === range.value"
          @click="setRange(range.value)"
        >
          {{ range.label }}
        </button>
      </div>
    </div>

    <p v-if="errorMessage" class="alert alert-error" role="alert">
      {{ errorMessage }}
      <button type="button" class="btn-link" @click="loadStats">다시 시도</button>
    </p>

    <div class="stat-grid">
      <AdminStatCard
        v-for="card in cards"
        :key="card.label"
        v-bind="card"
        :loading="loading && !stats"
      />
    </div>

    <div class="grid-2">
      <section class="card" aria-labelledby="ai-trend-title">
        <h2 id="ai-trend-title" class="section-title">일별 추이</h2>
        <div v-if="loading && !stats" class="skeleton chart-skeleton" />
        <div v-else-if="stats" class="trend-list" :class="{ dimmed: loading }">
          <AdminTrendChart title="호출 수" unit="건" :points="series('calls')" />
          <AdminTrendChart title="실패 수" unit="건" :points="series('failures')" />
        </div>
      </section>

      <div class="side-col">
        <section class="card" aria-labelledby="provider-title">
          <h2 id="provider-title" class="section-title">
            사용 모델
            <span v-if="fallbackRatio !== null" class="title-note">폴백 {{ fallbackRatio }}%</span>
          </h2>
          <p v-if="stats && !providers.length" class="empty">성공한 호출이 아직 없어요.</p>
          <template v-else-if="providers.length">
            <div
              class="stack"
              role="img"
              :aria-label="`모델 비율: ${providers.map((p) => `${p.label} ${p.ratio}%`).join(', ')}`"
            >
              <span
                v-for="p in providers"
                :key="p.provider"
                class="stack-seg"
                :style="{ width: `${p.ratio}%`, background: p.color }"
              />
            </div>
            <ul class="legend">
              <li v-for="p in providers" :key="p.provider">
                <span class="swatch" :style="{ background: p.color }" aria-hidden="true" />
                <span class="legend-label">{{ p.label }}</span>
                <span class="legend-value">{{ p.calls.toLocaleString() }}건 · {{ p.ratio }}%</span>
              </li>
            </ul>
            <details class="models">
              <summary>모델별 보기</summary>
              <ul>
                <li v-for="m in stats.providers" :key="m.usedModel">
                  <code>{{ m.usedModel }}</code>
                  <span>{{ m.calls.toLocaleString() }}건 · {{ m.ratio }}%</span>
                </li>
              </ul>
            </details>
          </template>
          <p class="note">
            성공한 호출 기준. GMS 가 실패하면 Gemini Gateway → Gemini API 순으로 넘어가요.
          </p>
        </section>

        <section class="card" aria-labelledby="type-title">
          <h2 id="type-title" class="section-title">유형별</h2>
          <table class="table type-table">
            <thead>
              <tr>
                <th
                  v-for="column in TYPE_COLUMNS"
                  :key="column.key"
                  scope="col"
                  :style="{ textAlign: column.align ?? 'left' }"
                >
                  {{ column.label }}
                </th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in stats?.byType ?? []" :key="row.callType">
                <th scope="row">{{ labelOf(AI_CALL_TYPES, row.callType) }}</th>
                <td class="num">{{ row.calls.toLocaleString() }}</td>
                <td class="num" :class="{ bad: row.failures > 0 }">
                  {{ row.failures.toLocaleString() }}
                </td>
                <td class="num">{{ formatRate(row.failureRate) }}</td>
                <td class="num">{{ formatMs(row.avgLatencyMs) }}</td>
                <td class="num">{{ formatMs(row.p95LatencyMs) }}</td>
              </tr>
            </tbody>
          </table>
        </section>
      </div>
    </div>

    <section class="failures" aria-labelledby="failure-title">
      <header class="section-head">
        <h2 id="failure-title" class="section-title">실패 기록</h2>
        <select
          class="input filter-select"
          aria-label="유형"
          :value="callType ?? ''"
          @change="setType($event.target.value)"
        >
          <option value="">유형 전체</option>
          <option v-for="type in AI_CALL_TYPES" :key="type.value" :value="type.value">
            {{ type.label }}
          </option>
        </select>
      </header>
      <AdminTable
        :columns="FAILURE_COLUMNS"
        :rows="failures?.content ?? []"
        row-key="callId"
        :loading="failuresLoading"
        :error="failuresError"
        empty-text="실패한 호출이 없어요."
        @retry="loadFailures"
      >
        <template #cell-calledAt="{ row }">
          <span class="date">{{ formatDateTime(row.calledAt) }}</span>
        </template>
        <template #cell-callType="{ row }">
          <AdminStatusBadge :label="labelOf(AI_CALL_TYPES, row.callType)" tone="muted" />
        </template>
        <template #cell-usedModel="{ row }">
          <code v-if="row.usedModel">{{ row.usedModel }}</code>
          <span v-else class="muted">–</span>
        </template>
        <template #cell-latencyMs="{ row }">{{ formatMs(row.latencyMs) }}</template>
        <template #cell-errorMessage="{ row }">
          <span class="error-text">{{ row.errorMessage ?? '–' }}</span>
        </template>
      </AdminTable>
      <AppPagination
        v-if="failures && failures.totalPages > 1"
        :page="failures.page"
        :total-pages="failures.totalPages"
        @change="changePage"
      />
    </section>
  </section>
</template>

<style scoped>
.ai-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
  max-width: 1400px;
}

.page-head,
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.lead {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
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

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.grid-2 {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(320px, 1fr);
  gap: 20px;
  align-items: start;
}

.side-col {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.section-title {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin: 0 0 12px;
  font-size: 16px;
}

.section-head .section-title {
  margin: 0;
}

.title-note {
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 600;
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
  height: 320px;
}

.stack {
  display: flex;
  gap: 2px;
  height: 14px;
  overflow: hidden;
  border-radius: 4px;
  background: var(--color-surface-subtle);
}

.stack-seg {
  display: block;
  height: 100%;
}

.legend {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 12px 0 0;
  padding: 0;
  list-style: none;
  font-size: 13.5px;
}

.legend li {
  display: flex;
  align-items: center;
  gap: 8px;
}

.swatch {
  width: 10px;
  height: 10px;
  flex-shrink: 0;
  border-radius: 3px;
}

.legend-label {
  flex: 1;
}

.legend-value {
  color: var(--color-text-sub);
  font-variant-numeric: tabular-nums;
}

.models {
  margin-top: 10px;
  font-size: 13px;
}

.models summary {
  color: var(--color-text-sub);
  cursor: pointer;
}

.models ul {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 8px 0 0;
  padding: 0;
  list-style: none;
}

.models li {
  display: flex;
  justify-content: space-between;
  gap: 8px;
}

code {
  font-size: 12.5px;
  /* anywhere 는 칸의 최소 너비를 한 글자로 만들어 오류 칸이 세로로 접힌다 */
  overflow-wrap: break-word;
}

.type-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.type-table th,
.type-table td {
  padding: 10px 12px;
  border-bottom: 1px solid var(--color-border);
}

.type-table thead th {
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
}

.type-table tbody tr:last-child th,
.type-table tbody tr:last-child td {
  border-bottom: none;
}

.type-table th[scope='row'] {
  font-weight: 600;
  text-align: left;
}

.num {
  text-align: right;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.num.bad {
  color: var(--color-danger);
  font-weight: 700;
}

.empty,
.note {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 13px;
}

.note {
  margin-top: 12px;
}

.failures {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.filter-select {
  width: auto;
  min-width: 140px;
}

.date,
.muted {
  color: var(--color-text-sub);
}

.error-text {
  color: var(--color-danger);
  overflow-wrap: break-word;
}

@media (max-width: 1279px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .grid-2 {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
