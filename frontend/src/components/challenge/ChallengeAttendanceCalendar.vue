<script setup>
import { computed } from 'vue'
import { addDays, periodDays, todayKst } from '@/utils/challenge'

/**
 * 챌린지 기간 달력 (일요일 시작). activityDates 에 있는 날을 칠하고, 오늘은 테두리,
 * 집계 시작(countingSince) 전 날은 흐리게 그린다. 날짜 없는 이전 기록(legacyCount)은 아래에 따로 적는다.
 */
const props = defineProps({
  startDate: { type: String, required: true },
  endDate: { type: String, required: true },
  activityDates: { type: Array, default: () => [] },
  countingSince: { type: String, default: null },
  goalType: { type: String, default: 'SOLVE_COUNT' },
  legacyCount: { type: Number, default: 0 },
})

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']
const today = todayKst()
const activeSet = computed(() => new Set(props.activityDates))
const countingFrom = computed(() => props.countingSince?.slice(0, 10) ?? props.startDate)
const word = computed(() => {
  if (props.goalType === 'STUDY_DAYS') return '출석'
  if (props.goalType === 'STREAK_SOLVE') return '인정된 날'
  return '활동한 날'
})

const weekdayOf = (dateText) => {
  const [y, m, d] = dateText.split('-').map(Number)
  return new Date(Date.UTC(y, m - 1, d)).getUTCDay()
}

const cells = computed(() => {
  const total = periodDays(props.startDate, props.endDate)
  const lead = weekdayOf(props.startDate)
  const list = Array.from({ length: lead }, (_, i) => ({ key: `pad-${i}`, pad: true }))
  for (let i = 0; i < total; i += 1) {
    const date = addDays(props.startDate, i)
    list.push({
      key: date,
      date,
      day: Number(date.slice(8)),
      month: Number(date.slice(5, 7)),
      showMonth: i === 0 || date.endsWith('-01'),
      active: activeSet.value.has(date),
      today: date === today,
      before: date < countingFrom.value,
      future: date > today,
    })
  }
  return list
})

const activeCount = computed(
  () => cells.value.filter((c) => !c.pad && c.active).length,
)

function cellLabel(cell) {
  const state = cell.active ? word.value : cell.before ? '집계 전' : cell.future ? '다가올 날' : ''
  return `${cell.month}월 ${cell.day}일${cell.today ? ' (오늘)' : ''}${state ? `, ${state}` : ''}`
}
</script>

<template>
  <div class="calendar">
    <p class="summary">
      {{ word }} <strong>{{ activeCount }}일</strong>
      <span v-if="legacyCount > 0" class="legacy">· 이전 기록 {{ legacyCount }}개 (날짜 없음)</span>
    </p>
    <div class="grid" role="list" :aria-label="`챌린지 기간 ${word} 달력`">
      <span v-for="w in WEEKDAYS" :key="w" class="weekday" aria-hidden="true">{{ w }}</span>
      <span
        v-for="cell in cells"
        :key="cell.key"
        class="cell"
        :class="{
          pad: cell.pad,
          active: cell.active,
          today: cell.today,
          before: cell.before,
          future: cell.future,
        }"
        :role="cell.pad ? undefined : 'listitem'"
        :aria-label="cell.pad ? undefined : cellLabel(cell)"
        :aria-hidden="cell.pad ? 'true' : undefined"
      >
        <template v-if="!cell.pad">
          <small v-if="cell.showMonth" class="month">{{ cell.month }}월</small>
          {{ cell.day }}
        </template>
      </span>
    </div>
    <ul class="legend" aria-hidden="true">
      <li><span class="dot active" />{{ word }}</li>
      <li><span class="dot today" />오늘</li>
      <li><span class="dot before" />집계 전</li>
    </ul>
  </div>
</template>

<style scoped>
.summary {
  margin: 0 0 12px;
  font-size: 14px;
  color: var(--color-text-sub);
}

.summary strong {
  color: var(--color-text);
}

.legacy {
  margin-left: 4px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 6px;
}

.weekday {
  font-size: 12px;
  font-weight: 600;
  text-align: center;
  color: var(--color-text-muted);
}

.cell {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  aspect-ratio: 1;
  max-height: 52px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-sub);
  background: var(--color-surface-subtle);
  border: 2px solid transparent;
  border-radius: var(--radius-sm);
}

.cell.pad {
  background: none;
}

.cell.future {
  color: var(--color-text-muted);
  background: var(--color-surface);
  border: 1px dashed var(--color-border);
}

.cell.before {
  opacity: 0.45;
}

.cell.active {
  color: #fff;
  background: var(--color-primary);
}

.cell.today {
  border-color: var(--color-warn);
}

.month {
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
}

.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  margin: 12px 0 0;
  padding: 0;
  font-size: 12px;
  color: var(--color-text-muted);
  list-style: none;
}

.legend li {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.dot {
  width: 12px;
  height: 12px;
  border-radius: 4px;
  background: var(--color-surface-subtle);
}

.dot.active {
  background: var(--color-primary);
}

.dot.today {
  border: 2px solid var(--color-warn);
}

.dot.before {
  opacity: 0.45;
}
</style>
