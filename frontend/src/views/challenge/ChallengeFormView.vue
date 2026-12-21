<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink, onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { createAdminChallenge } from '@/api/admin'
import { createChallenge } from '@/api/challenge'
import ChallengeBanner from '@/components/challenge/ChallengeBanner.vue'
import ChallengeCard from '@/components/challenge/ChallengeCard.vue'
import AppModal from '@/components/common/AppModal.vue'
import FormField from '@/components/common/FormField.vue'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import {
  ALL_CATEGORY,
  CHALLENGE_CATEGORIES,
  CHALLENGE_LIMITS as L,
  GOAL_TYPES,
  addDays,
  goalTypeOf,
  usesDailyMin,
  periodDays,
  todayKst,
} from '@/utils/challenge'
import {
  CHALLENGE_TEMPLATES,
  matchesTemplate,
  templateToForm,
} from '@/utils/challengeTemplates'
import { getErrorField, getErrorMessage } from '@/utils/error'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

// 관리자 공식 챌린지 개설(/admin/challenges/new)도 같은 폼을 쓴다. 개설 상한이 없고, 관리자는 참여하지 않는다.
const isOfficial = route.name === 'admin-challenge-new'
const listRoute = isOfficial ? { name: 'admin-challenges' } : { name: 'challenges' }
const toast = useToastStore()

const today = todayKst()
const form = reactive({
  goalType: 'SOLVE_COUNT',
  category: ALL_CATEGORY,
  targetCount: 30,
  dailyMin: 3,
  startDate: today,
  endDate: addDays(today, 13),
  unlimited: true,
  maxParticipants: 30,
  title: '',
  description: '',
  imageUrl: '',
})
const errors = reactive({})
const submitting = ref(false)
const submitError = ref('')
let saved = false

const initialSnapshot = JSON.stringify(form)
const isDirty = computed(() => JSON.stringify(form) !== initialSnapshot)

// 추천 템플릿 칩 (§15-4, T-FB3-1 ~ 4). 칩은 폼만 채우고 제출은 사용자가 한다 (Q32).
// 선택 표시는 지금 폼 값이 템플릿 그대로일 때만 켜져, 값을 고치면 저절로 꺼진다.
const selectedTemplate = computed(
  () => CHALLENGE_TEMPLATES.find((t) => matchesTemplate(form, t, today))?.key ?? null,
)
const templateConfirmOpen = ref(false)
const pendingTemplate = ref(null)

function fillTemplate(template) {
  Object.assign(form, templateToForm(template, today, form.dailyMin))
  Object.keys(errors).forEach((key) => delete errors[key])
  submitError.value = ''
}

/** 이미 입력한 값이 있으면 덮어쓰기 전에 묻는다. 처음 상태 · 다른 템플릿 그대로인 상태는 바로 바꾼다. */
function applyTemplate(template) {
  if (selectedTemplate.value === template.key) return
  if (isDirty.value && !selectedTemplate.value) {
    pendingTemplate.value = template
    templateConfirmOpen.value = true
    return
  }
  fillTemplate(template)
}

function confirmTemplate() {
  if (pendingTemplate.value) fillTemplate(pendingTemplate.value)
  pendingTemplate.value = null
  templateConfirmOpen.value = false
}

// 배너 이미지 미리보기 (§15-3, T-FB2-0 · 1). 형식이 맞는 주소만 그려 본다 (javascript: · data: 는 그리지 않음).
const imagePreviewUrl = computed(() => {
  const url = form.imageUrl.trim()
  return /^https?:\/\/\S+$/i.test(url) && url.length <= L.imageUrlMax ? url : ''
})
const imageState = ref('') // '' · 'loaded' · 'failed'
watch(imagePreviewUrl, () => {
  imageState.value = ''
})

const goal = computed(() => goalTypeOf(form.goalType))
const days = computed(() => periodDays(form.startDate, form.endDate))
const targetMax = computed(() => goal.value.max ?? Math.max(1, days.value))
const startMax = addDays(today, L.startWithinDays)
const endMax = computed(() =>
  form.startDate ? addDays(form.startDate, L.periodMaxDays - 1) : undefined,
)

// 출석 · 연속 목표는 기간 일수를 넘을 수 없으므로, 유형 · 기간을 바꾸면 목표를 기간 안으로 맞춘다.
watch([() => form.goalType, days], () => {
  if (usesDailyMin(form.goalType) && days.value > 0 && Number(form.targetCount) > days.value) {
    form.targetCount = days.value
  }
})

const targetLabel = computed(() => {
  if (form.goalType === 'STUDY_DAYS') return '목표 출석 일수'
  if (form.goalType === 'STREAK_SOLVE') return '목표 연속 일수'
  return '목표 수치'
})

const isInt = (value) => Number.isInteger(Number(value)) && String(value).trim() !== ''

/** 서버 규칙(설계 §4-3)과 같은 검사. 통과하면 true */
function validate() {
  Object.keys(errors).forEach((key) => delete errors[key])
  const title = form.title.trim()
  if (title.length < L.titleMin || title.length > L.titleMax) {
    errors.title = `제목은 ${L.titleMin} ~ ${L.titleMax}자로 적어 주세요.`
  }
  if (form.description.length > L.descriptionMax) {
    errors.description = `설명은 ${L.descriptionMax.toLocaleString()}자 이하로 적어 주세요.`
  }
  if (!form.startDate || form.startDate < today || form.startDate > startMax) {
    errors.startDate = `시작일은 오늘부터 ${L.startWithinDays}일 안에서 골라 주세요.`
  }
  if (!form.endDate || form.endDate < form.startDate) {
    errors.endDate = '종료일은 시작일과 같거나 뒤여야 해요.'
  } else if (days.value > L.periodMaxDays) {
    errors.endDate = `기간은 최대 ${L.periodMaxDays}일까지예요.`
  }
  const target = Number(form.targetCount)
  if (!isInt(form.targetCount) || target < 1 || target > targetMax.value) {
    errors.targetCount =
      usesDailyMin(form.goalType)
        ? `목표 일수는 1 ~ ${targetMax.value}일(기간 일수)로 정해 주세요.`
        : `목표 수치는 1 ~ ${targetMax.value}로 정해 주세요.`
  }
  if (usesDailyMin(form.goalType)) {
    const n = Number(form.dailyMin)
    if (!isInt(form.dailyMin) || n < L.dailyMinMin || n > L.dailyMinMax) {
      errors.dailyMin = `하루 기준은 ${L.dailyMinMin} ~ ${L.dailyMinMax}문제로 정해 주세요.`
    }
  }
  if (!form.unlimited) {
    const n = Number(form.maxParticipants)
    if (!isInt(form.maxParticipants) || n < L.participantsMin || n > L.participantsMax) {
      errors.maxParticipants = `정원은 ${L.participantsMin} ~ ${L.participantsMax}명으로 정해 주세요.`
    }
  }
  const url = form.imageUrl.trim()
  if (url && (!/^https?:\/\//i.test(url) || url.length > L.imageUrlMax)) {
    errors.imageUrl = 'http:// 또는 https:// 로 시작하는 주소를 넣어 주세요.'
  }
  return Object.keys(errors).length === 0
}

function payload() {
  return {
    title: form.title.trim(),
    description: form.description.trim() || null,
    category: form.category,
    goalType: form.goalType,
    targetCount: Number(form.targetCount),
    dailyMin: usesDailyMin(form.goalType) ? Number(form.dailyMin) : null,
    maxParticipants: form.unlimited ? null : Number(form.maxParticipants),
    imageUrl: form.imageUrl.trim() || null,
    startDate: form.startDate,
    endDate: form.endDate,
  }
}

async function submit() {
  submitError.value = ''
  if (!validate()) return
  submitting.value = true
  try {
    if (isOfficial) {
      const { data } = await createAdminChallenge(payload())
      saved = true
      toast.success('공식 챌린지를 열었어요.')
      router.push({ name: 'admin-challenges', query: { detail: data.challengeId } })
      return
    }
    const { data } = await createChallenge(payload())
    saved = true
    toast.success('챌린지를 열었어요. 나도 자동으로 참여했어요!')
    router.push({ name: 'challenge-detail', params: { challengeId: data.challengeId } })
  } catch (error) {
    const field = getErrorField(error)
    if (field && field in form) errors[field] = getErrorMessage(error)
    else submitError.value = getErrorMessage(error, '챌린지를 열지 못했어요.')
  } finally {
    submitting.value = false
  }
}

/** 미리보기 카드 (목록과 같은 모양) */
const previewChallenge = computed(() => {
  const upcoming = form.startDate > today
  const p = payload()
  return {
    ...p,
    targetCount: Number(form.targetCount) || 0,
    dailyMin: Number(form.dailyMin) || 1,
    status: upcoming ? 'upcoming' : 'ongoing',
    daysLeft: upcoming ? periodDays(today, form.startDate) - 1 : Math.max(0, days.value - 1),
    official: isOfficial,
    participantCount: isOfficial ? 0 : 1,
    myParticipation: null,
    creator: { nickname: auth.member?.nickname ?? '나' },
  }
})

onBeforeRouteLeave(() => {
  if (saved || !isDirty.value) return true
  return window.confirm('작성 중인 내용이 사라져요. 페이지를 떠날까요?')
})
</script>

<template>
  <section class="form-page">
    <RouterLink :to="listRoute" class="back-link">← 챌린지 목록</RouterLink>
    <h1 class="page-title">{{ isOfficial ? '공식 챌린지 열기' : '챌린지 열기' }}</h1>
    <p v-if="isOfficial" class="page-desc">
      공식 배지가 붙고, 등급 · 완주 보상으로 AI 크레딧이 지급돼요. 개설 수 제한이 없고, 관리자는
      참여하지 않아요.
    </p>
    <p v-else class="page-desc">
      목표를 정하면 참여자들이 문제를 풀 때마다 진행도가 저절로 올라가요. 연 사람도 자동으로 참여해요.
    </p>

    <div class="layout">
      <form class="card form" novalidate @submit.prevent="submit">
        <div class="templates">
          <p id="template-label" class="legend">추천 템플릿 <small>한 번에 채우고, 고친 뒤 열 수 있어요</small></p>
          <div class="template-chips" role="group" aria-labelledby="template-label">
            <button
              v-for="t in CHALLENGE_TEMPLATES"
              :key="t.key"
              type="button"
              class="template-chip"
              :class="{ selected: selectedTemplate === t.key }"
              :aria-pressed="selectedTemplate === t.key"
              @click="applyTemplate(t)"
            >
              <span aria-hidden="true">{{ t.icon }}</span> {{ t.label }}
            </button>
          </div>
        </div>

        <fieldset class="goal-types">
          <legend class="legend">목표 유형 <span class="required">*</span></legend>
          <label
            v-for="type in GOAL_TYPES"
            :key="type.value"
            class="goal-option"
            :class="{ selected: form.goalType === type.value }"
          >
            <input v-model="form.goalType" type="radio" name="goalType" :value="type.value" />
            <span class="goal-name"><span aria-hidden="true">{{ type.icon }}</span> {{ type.label }}</span>
            <span class="goal-desc">{{ type.desc }}</span>
          </label>
        </fieldset>

        <FormField id="category" label="대상 영역" hint="이 영역의 문제만 세요." v-slot="{ aria }">
          <select v-bind="aria" v-model="form.category" class="input">
            <option :value="ALL_CATEGORY">전체 영역</option>
            <option v-for="category in CHALLENGE_CATEGORIES" :key="category" :value="category">
              {{ category }}
            </option>
          </select>
        </FormField>

        <div class="form-row">
          <FormField id="startDate" label="시작일" required :error="errors.startDate" v-slot="{ aria }">
            <input
              v-bind="aria"
              v-model="form.startDate"
              type="date"
              class="input"
              :class="{ invalid: errors.startDate }"
              :min="today"
              :max="startMax"
            />
          </FormField>
          <FormField
            id="endDate"
            label="종료일"
            required
            :error="errors.endDate"
            :hint="days > 0 ? `기간 ${days}일 (최대 ${L.periodMaxDays}일)` : ''"
            v-slot="{ aria }"
          >
            <input
              v-bind="aria"
              v-model="form.endDate"
              type="date"
              class="input"
              :class="{ invalid: errors.endDate }"
              :min="form.startDate"
              :max="endMax"
            />
          </FormField>
        </div>

        <div class="form-row">
          <FormField
            id="targetCount"
            :label="targetLabel"
            required
            :error="errors.targetCount"
            :hint="`1 ~ ${targetMax}${goal.unit === '일' ? '일' : '개'}`"
            v-slot="{ aria }"
          >
            <div class="with-unit">
              <input
                v-bind="aria"
                v-model="form.targetCount"
                type="number"
                inputmode="numeric"
                class="input"
                :class="{ invalid: errors.targetCount }"
                min="1"
                :max="targetMax"
              />
              <span class="unit">{{ goal.unit }}</span>
            </div>
          </FormField>
          <FormField
            v-if="usesDailyMin(form.goalType)"
            id="dailyMin"
            label="하루 기준"
            required
            :error="errors.dailyMin"
            :hint="form.goalType === 'STREAK_SOLVE' ? '하루에 서로 다른 문제를 이만큼 풀면 그날 연속 인정' : '하루에 서로 다른 문제를 이만큼 풀면 출석'"
            v-slot="{ aria }"
          >
            <div class="with-unit">
              <input
                v-bind="aria"
                v-model="form.dailyMin"
                type="number"
                inputmode="numeric"
                class="input"
                :class="{ invalid: errors.dailyMin }"
                :min="L.dailyMinMin"
                :max="L.dailyMinMax"
              />
              <span class="unit">문제</span>
            </div>
          </FormField>
        </div>

        <FormField id="maxParticipants" label="정원" :error="errors.maxParticipants" v-slot="{ aria }">
          <div class="participants">
            <label class="check">
              <input v-model="form.unlimited" type="checkbox" />
              제한 없음
            </label>
            <div v-if="!form.unlimited" class="with-unit">
              <input
                v-bind="aria"
                v-model="form.maxParticipants"
                type="number"
                inputmode="numeric"
                class="input"
                :class="{ invalid: errors.maxParticipants }"
                :min="L.participantsMin"
                :max="L.participantsMax"
              />
              <span class="unit">명</span>
            </div>
          </div>
        </FormField>

        <FormField
          id="title"
          label="제목"
          required
          :error="errors.title"
          :hint="`${form.title.trim().length} / ${L.titleMax}자`"
          v-slot="{ aria }"
        >
          <input
            v-bind="aria"
            v-model="form.title"
            type="text"
            class="input"
            :class="{ invalid: errors.title }"
            :maxlength="L.titleMax"
            placeholder="예: 12월 매일 3문제 출석"
          />
        </FormField>

        <FormField
          id="description"
          label="설명"
          optional
          :error="errors.description"
          :hint="`${form.description.length.toLocaleString()} / ${L.descriptionMax.toLocaleString()}자`"
          v-slot="{ aria }"
        >
          <textarea
            v-bind="aria"
            v-model="form.description"
            class="input"
            :class="{ invalid: errors.description }"
            rows="4"
            :maxlength="L.descriptionMax"
            placeholder="함께할 규칙이나 응원의 말을 적어 주세요."
          />
        </FormField>

        <FormField
          id="imageUrl"
          label="배너 이미지 주소"
          optional
          :error="errors.imageUrl"
          v-slot="{ aria }"
        >
          <input
            v-bind="aria"
            v-model="form.imageUrl"
            type="url"
            class="input"
            :class="{ invalid: errors.imageUrl }"
            :maxlength="L.imageUrlMax"
            placeholder="https://"
          />
        </FormField>
        <p class="image-hint">
          가로로 긴 이미지(약 3:1)가 잘 어울려요. https 주소를 권장해요. 비워 두면 유형별 기본 배너가 보여요.
        </p>
        <div v-if="imagePreviewUrl" class="image-preview">
          <ChallengeBanner
            :image-url="imagePreviewUrl"
            :goal-type="form.goalType"
            @load-error="imageState = 'failed'"
            @loaded="imageState = 'loaded'"
          />
          <p v-if="imageState === 'failed'" class="image-failed" role="status">
            이미지를 불러오지 못했어요. 주소를 확인해 주세요. 그래도 저장할 수 있고, 화면에는 기본 배너가 보여요.
          </p>
        </div>

        <p v-if="submitError" class="alert alert-error" role="alert">{{ submitError }}</p>

        <div class="form-actions">
          <RouterLink :to="listRoute" class="btn btn-secondary">취소</RouterLink>
          <button type="submit" class="btn btn-primary" :disabled="submitting">
            {{ submitting ? '여는 중…' : isOfficial ? '공식 챌린지 열기' : '챌린지 열기' }}
          </button>
        </div>
      </form>

      <aside class="preview">
        <p class="preview-label">미리보기</p>
        <ChallengeCard :challenge="previewChallenge" preview />
      </aside>
    </div>

    <AppModal v-model:open="templateConfirmOpen" title="템플릿으로 바꿀까요?">
      <p class="confirm-message">
        입력한 내용을 ‘{{ pendingTemplate?.label }}’ 템플릿으로 바꿀까요? 정원과 이미지 주소는 그대로 둬요.
      </p>
      <template #footer>
        <button type="button" class="btn btn-secondary" @click="templateConfirmOpen = false">
          그대로 두기
        </button>
        <button type="button" class="btn btn-primary" @click="confirmTemplate">바꾸기</button>
      </template>
    </AppModal>
  </section>
</template>

<style scoped>
.form-page {
  max-width: 1040px;
  margin: 0 auto;
}

.back-link {
  display: inline-block;
  margin-bottom: 14px;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text-sub);
}

.layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 20px;
  align-items: start;
}

.goal-types {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
  margin: 0;
  padding: 0;
  border: none;
}

.legend {
  grid-column: 1 / -1;
  margin-bottom: 4px;
  font-size: 14px;
  font-weight: 600;
}

.legend .required {
  color: var(--color-danger);
}

.goal-option {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  cursor: pointer;
}

.goal-option:focus-within {
  outline: 2px solid var(--color-primary);
  outline-offset: 2px;
}

.goal-option.selected {
  background: var(--color-primary-soft);
  border-color: var(--color-primary);
}

.goal-option input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}

.goal-name {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 15px;
  font-weight: 700;
}

.goal-desc {
  font-size: 13px;
  line-height: 1.45;
  color: var(--color-text-sub);
  word-break: keep-all;
}

.with-unit {
  display: flex;
  align-items: center;
  gap: 8px;
}

.with-unit .input {
  max-width: 160px;
}

.unit {
  font-size: 14px;
  color: var(--color-text-sub);
}

.participants {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.preview {
  position: sticky;
  top: 88px;
}

.preview-label {
  margin: 0 0 8px;
  font-size: 13px;
  font-weight: 700;
  color: var(--color-text-muted);
}

.templates .legend {
  margin: 0 0 8px;
}

.templates .legend small {
  margin-left: 6px;
  font-weight: 400;
  color: var(--color-text-sub);
}

.template-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.template-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-height: 36px;
  padding: 0 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  font-size: 13.5px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}

.template-chip:hover {
  border-color: var(--color-primary);
}

.template-chip.selected {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.image-hint {
  margin: -6px 0 0;
  font-size: 13px;
  line-height: 1.5;
  color: var(--color-text-sub);
}

.image-preview {
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: 12px;
}

.image-failed {
  margin: 0;
  padding: 10px 14px;
  font-size: 13px;
  line-height: 1.5;
  color: var(--color-warn);
  background: var(--color-warn-bg);
}

.confirm-message {
  margin: 0;
  line-height: 1.6;
}

@media (max-width: 900px) {
  .layout {
    grid-template-columns: minmax(0, 1fr);
  }

  .preview {
    position: static;
  }
}

@media (max-width: 480px) {
  /* 모바일은 칩을 한 줄로 두고 가로로 넘긴다 (§15-4, T-FB3-6) */
  .template-chips {
    flex-wrap: nowrap;
    overflow-x: auto;
    scroll-snap-type: x proximity;
    padding-bottom: 4px;
    -webkit-overflow-scrolling: touch;
  }

  .template-chip {
    scroll-snap-align: start;
  }

  .goal-types {
    grid-template-columns: minmax(0, 1fr);
  }

  .form-actions .btn {
    flex: 1;
  }
}
</style>
