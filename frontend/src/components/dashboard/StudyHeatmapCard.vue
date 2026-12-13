<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  studyLogs: { type: Array, default: () => [] },
  recentTrends: { type: Array, default: () => [] },
  streakDays: { type: Number, default: 0 },
  weeks: { type: Number, default: 16 },
})

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

function toLocalYmd(date) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function normalizeYmd(raw) {
  if (!raw) return ''
  const str = String(raw).trim()
  const match = str.match(/^(\d{4}-\d{2}-\d{2})/)
  return match ? match[1] : ''
}

function extractSolvedCount(log) {
  const candidate =
    log?.solvedCount ??
    log?.totalSolvedCount ??
    log?.problemCount ??
    log?.detailCount ??
    (Array.isArray(log?.details) ? log.details.length : null)
  const num = Number(candidate)
  return Number.isFinite(num) && num > 0 ? num : 0
}

function extractCorrectCount(log) {
  const candidate = log?.correctCount ?? log?.totalCorrectCount ?? 0
  const num = Number(candidate)
  return Number.isFinite(num) && num > 0 ? num : 0
}

function getLevel(solvedCount, sessionCount) {
  if (solvedCount >= 10) return 4
  if (solvedCount >= 6) return 3
  if (solvedCount >= 3) return 2
  if (solvedCount >= 1 || sessionCount >= 1) return 1
  return 0
}

const todayYmd = toLocalYmd(new Date())
const activeYmd = ref(todayYmd)

const dayMap = computed(() => {
  const map = new Map()

  const ensure = (ymd) => {
    if (!map.has(ymd)) {
      map.set(ymd, {
        date: ymd,
        solvedCount: 0,
        correctCount: 0,
        sessionCount: 0,
        titles: [],
      })
    }
    return map.get(ymd)
  }

  for (const log of props.studyLogs) {
    const ymd = normalizeYmd(log?.studyDate ?? log?.date ?? log?.createdAt)
    if (!ymd) continue
    const entry = ensure(ymd)
    entry.sessionCount += 1
    entry.solvedCount += extractSolvedCount(log)
    entry.correctCount += extractCorrectCount(log)
    if (log?.title && entry.titles.length < 2) {
      entry.titles.push(String(log.title))
    }
  }

  // 최근 7일 recentTrends는 study_log_detail 직접 집계 값이므로 더 큰 값으로 보정
  for (const trend of props.recentTrends) {
    const ymd = normalizeYmd(trend?.studyDate)
    if (!ymd) continue
    const entry = ensure(ymd)
    const tSolved = Number(trend?.solvedCount || 0)
    const tCorrect = Number(trend?.correctCount || 0)
    if (tSolved > entry.solvedCount) {
      entry.solvedCount = tSolved
      entry.correctCount = tCorrect
    }
  }

  return map
})

const gridData = computed(() => {
  const now = new Date()
  now.setHours(0, 0, 0, 0)

  const todayDow = now.getDay() // 0(일) ~ 6(토)
  const start = new Date(now)
  start.setDate(now.getDate() - todayDow - (props.weeks - 1) * 7)

  const columns = []
  const monthLabels = []
  let prevMonth = -1
  let activeDays = 0
  let longestStreak = 0
  let runningStreak = 0
  let totalSolvedWindow = 0

  for (let w = 0; w < props.weeks; w++) {
    const cells = []
    let colMonth = -1

    for (let d = 0; d < 7; d++) {
      const cur = new Date(start)
      cur.setDate(start.getDate() + w * 7 + d)
      const ymd = toLocalYmd(cur)
      const isFuture = cur.getTime() > now.getTime()

      if (d === 0 || (w === 0 && d === 0)) {
        colMonth = cur.getMonth() + 1
      }

      const rec = dayMap.value.get(ymd)
      const solvedCount = rec?.solvedCount ?? 0
      const correctCount = rec?.correctCount ?? 0
      const sessionCount = rec?.sessionCount ?? 0
      const level = isFuture ? -1 : getLevel(solvedCount, sessionCount)

      if (!isFuture) {
        if (level > 0) {
          activeDays += 1
          runningStreak += 1
          if (runningStreak > longestStreak) longestStreak = runningStreak
        } else {
          runningStreak = 0
        }
        totalSolvedWindow += solvedCount
      }

      cells.push({
        date: ymd,
        weekday: WEEKDAYS[d],
        isFuture,
        isToday: ymd === todayYmd,
        solvedCount,
        correctCount,
        sessionCount,
        titles: rec?.titles ?? [],
        level,
      })
    }

    // 해당 주에 1일이 포함되면 새 월 라벨 표시
    const firstDayCell = cells.find((c) => c.date.endsWith('-01') && !c.isFuture)
    const displayMonth = firstDayCell
      ? Number(firstDayCell.date.slice(5, 7))
      : w === 0
        ? colMonth
        : -1

    const label =
      displayMonth > 0 && displayMonth !== prevMonth ? `${displayMonth}월` : ''
    if (label) prevMonth = displayMonth

    monthLabels.push(label)
    columns.push(cells)
  }

  return {
    columns,
    monthLabels,
    activeDays,
    longestStreak: Math.max(longestStreak, props.streakDays || 0),
    totalSolvedWindow,
  }
})

const selectedCell = computed(() => {
  for (const col of gridData.value.columns) {
    const found = col.find((c) => c.date === activeYmd.value && !c.isFuture)
    if (found) return found
  }
  const rec = dayMap.value.get(todayYmd)
  return {
    date: todayYmd,
    weekday: WEEKDAYS[new Date().getDay()],
    solvedCount: rec?.solvedCount ?? 0,
    correctCount: rec?.correctCount ?? 0,
    sessionCount: rec?.sessionCount ?? 0,
    titles: rec?.titles ?? [],
    level: getLevel(rec?.solvedCount ?? 0, rec?.sessionCount ?? 0),
  }
})

function selectCell(cell) {
  if (cell.isFuture) return
  activeYmd.value = cell.date
}
</script>

<template>
  <article class="card heatmap-card">
    <div class="hm-head">
      <div>
        <span class="hm-kicker">STUDY STREAK · LAST {{ weeks }} WEEKS</span>
        <h2 class="section-title">학습 잔디</h2>
        <p class="section-sub">
          최근 {{ weeks }}주간 매일의 풀이·학습 세션을 잔디로 기록합니다. 날짜 칸을 눌러 상세 내역을 확인하세요.
        </p>
      </div>

      <div class="hm-stats">
        <div class="hm-stat-chip">
          <span class="stat-label">활동일</span>
          <strong>{{ gridData.activeDays }}일</strong>
        </div>
        <div class="hm-stat-chip">
          <span class="stat-label">최장 연속</span>
          <strong class="val-emerald">{{ gridData.longestStreak }}일</strong>
        </div>
      </div>
    </div>

    <div class="hm-scroll">
      <div class="hm-grid-wrap">
        <!-- 월 라벨 행 -->
        <div class="hm-months" :style="{ '--weeks': weeks }">
          <span class="day-gutter" aria-hidden="true"></span>
          <span v-for="(label, idx) in gridData.monthLabels" :key="`m-${idx}`" class="month-label">
            {{ label }}
          </span>
        </div>

        <!-- 요일 + 잔디 셀 -->
        <div class="hm-body">
          <div class="weekday-col" aria-hidden="true">
            <span>일</span>
            <span></span>
            <span>화</span>
            <span></span>
            <span>목</span>
            <span></span>
            <span>토</span>
          </div>

          <div class="weeks-grid" :style="{ '--weeks': weeks }" role="grid" aria-label="최근 16주 학습 잔디">
            <div v-for="(col, wIdx) in gridData.columns" :key="`w-${wIdx}`" class="week-col">
              <button v-for="cell in col" :key="cell.date" type="button" class="grass-cell" :class="[
                cell.isFuture ? 'is-future' : `lv-${cell.level}`,
                {
                  'is-today': cell.isToday,
                  'is-selected': !cell.isFuture && cell.date === selectedCell.date,
                },
              ]" :disabled="cell.isFuture" :aria-label="cell.isFuture
                    ? `${cell.date} 예정`
                    : `${cell.date} (${cell.weekday}): 풀이 ${cell.solvedCount}문항, 세션 ${cell.sessionCount}건`
                  " :title="cell.isFuture
                    ? ''
                    : `${cell.date} (${cell.weekday}) · ${cell.solvedCount > 0
                      ? `${cell.solvedCount}문항 풀이 (정답 ${cell.correctCount})`
                      : cell.sessionCount > 0
                        ? `학습 세션 ${cell.sessionCount}건`
                        : '학습 기록 없음'
                    }`
                  " @mouseenter="selectCell(cell)" @focus="selectCell(cell)" @click="selectCell(cell)" />
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 하단 선택 날짜 상세 + 범례 -->
    <div class="hm-foot">
      <div class="selected-info">
        <span class="sel-date">{{ selectedCell.date }} ({{ selectedCell.weekday }})</span>
        <span v-if="selectedCell.solvedCount > 0" class="sel-detail">
          <strong>{{ selectedCell.solvedCount }}문항</strong> 풀이 · 정답 {{ selectedCell.correctCount }}문항
          <template v-if="selectedCell.sessionCount > 0">
            · 세션 {{ selectedCell.sessionCount }}건
          </template>
        </span>
        <span v-else-if="selectedCell.sessionCount > 0" class="sel-detail">
          학습 세션 <strong>{{ selectedCell.sessionCount }}건</strong> 기록
          <template v-if="selectedCell.titles.length">
            ({{ selectedCell.titles.join(', ') }})
          </template>
        </span>
        <span v-else class="sel-detail sel-empty">이날은 학습 기록이 없습니다.</span>
      </div>

      <div class="hm-legend" aria-label="잔디 강도 범례">
        <span>적음</span>
        <i class="legend-box lv-0"></i>
        <i class="legend-box lv-1"></i>
        <i class="legend-box lv-2"></i>
        <i class="legend-box lv-3"></i>
        <i class="legend-box lv-4"></i>
        <span>많음</span>
      </div>
    </div>
  </article>
</template>

<style scoped>
.heatmap-card {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.hm-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 14px;
  flex-wrap: wrap;
}

.hm-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-success, #059669);
  margin-bottom: 4px;
}

.section-title {
  margin: 0 0 4px;
  font-size: 17.5px;
  font-weight: 800;
}

.section-sub {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.hm-stats {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.hm-stat-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 12px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-bg);
  font-size: 13px;
}

.stat-label {
  color: var(--color-text-sub);
  font-weight: 600;
}

.hm-stat-chip strong {
  font-size: 14.5px;
  font-weight: 800;
  color: var(--color-text);
  font-variant-numeric: tabular-nums;
}

.val-emerald {
  color: var(--color-success, #059669) !important;
}

.hm-scroll {
  overflow-x: auto;
  padding-bottom: 4px;
}

.hm-grid-wrap {
  display: inline-flex;
  flex-direction: column;
  gap: 6px;
  min-width: 100%;
}

.hm-months {
  display: grid;
  grid-template-columns: 24px repeat(var(--weeks), minmax(16px, 1fr));
  gap: 5px;
  align-items: end;
}

.month-label {
  font-size: 11px;
  font-weight: 700;
  color: var(--color-text-muted);
  white-space: nowrap;
}

.hm-body {
  display: flex;
  gap: 5px;
  align-items: stretch;
}

.weekday-col {
  width: 24px;
  flex-shrink: 0;
  display: grid;
  grid-template-rows: repeat(7, 1fr);
  gap: 5px;
  font-size: 10.5px;
  font-weight: 600;
  color: var(--color-text-muted);
  align-items: center;
}

.weeks-grid {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(var(--weeks), minmax(16px, 1fr));
  gap: 5px;
}

.week-col {
  display: grid;
  grid-template-rows: repeat(7, 1fr);
  gap: 5px;
}

.grass-cell {
  width: 100%;
  aspect-ratio: 1 / 1;
  min-width: 14px;
  max-width: 24px;
  padding: 0;
  border-radius: 4px;
  border: 1px solid transparent;
  cursor: pointer;
  transition: transform 0.12s ease, box-shadow 0.12s ease;
}

.grass-cell:not(:disabled):hover {
  transform: scale(1.14);
  z-index: 2;
}

.grass-cell.is-future {
  background: transparent;
  border-color: transparent;
  cursor: default;
}

.lv-0 {
  background: #edf2f7;
  border-color: #e2e8f0;
}

.lv-1 {
  background: #bbf7d0;
  border-color: #86efac;
}

.lv-2 {
  background: #4ade80;
  border-color: #22c55e;
}

.lv-3 {
  background: #16a34a;
  border-color: #15803d;
}

.lv-4 {
  background: #14532d;
  border-color: #052e16;
}

.grass-cell.is-today {
  box-shadow: 0 0 0 1.5px var(--color-primary);
}

.grass-cell.is-selected {
  box-shadow: 0 0 0 2px #0f172a;
}

.hm-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding-top: 10px;
  border-top: 1px solid var(--color-border);
  font-size: 13px;
}

.selected-info {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.sel-date {
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
  font-size: 12px;
  font-weight: 800;
  color: var(--color-text);
  font-variant-numeric: tabular-nums;
}

.sel-detail {
  color: var(--color-text);
}

.sel-empty {
  color: var(--color-text-muted);
}

.hm-legend {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 11.5px;
  color: var(--color-text-muted);
}

.legend-box {
  display: inline-block;
  width: 12px;
  height: 12px;
  border-radius: 3px;
  border: 1px solid transparent;
}

@media (max-width: 640px) {
  .hm-months {
    grid-template-columns: 20px repeat(var(--weeks), 16px);
    gap: 4px;
  }

  .weekday-col {
    width: 20px;
    gap: 4px;
  }

  .weeks-grid {
    grid-template-columns: repeat(var(--weeks), 16px);
    gap: 4px;
  }

  .week-col {
    gap: 4px;
  }
}
</style>
