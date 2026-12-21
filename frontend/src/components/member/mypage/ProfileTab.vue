<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate } from 'vue-router'
import { checkNickname } from '@/api/auth'
import { updateMe } from '@/api/member'
import { useAuthStore } from '@/stores/auth'
import { getErrorField, getErrorMessage } from '@/utils/error'
import { useAvailabilityCheck } from '@/composables/useAvailabilityCheck'
import { focusField, useFormValidation } from '@/composables/useFormValidation'
import FormField from '@/components/common/FormField.vue'
import {
  SCHOOL_LEVELS,
  GRADES_BY_SCHOOL,
  NICKNAME_MAX_LENGTH,
  validateDailyGoalCount,
  validateNickname,
} from '@/constants/member'

/**
 * 마이페이지 "프로필" 탭: 프로필 · 학습 목표 수정.
 * 폼 값이 서버 값(auth.member)과 다르면 다른 페이지 · 다른 탭으로 가거나 새로고침할 때 확인창을 띄운다.
 * (저장에 성공하거나 되돌리면 폼이 서버 값과 같아져 더는 묻지 않는다)
 */
const props = defineProps({
  // 이번 방문에서 최신 회원 정보를 받았는지. 받기 전에는 폼을 잠근다. (오래된 값으로 덮어쓰지 않게)
  profileReady: { type: Boolean, default: false },
  loading: { type: Boolean, default: false },
})

const auth = useAuthStore()
const member = computed(() => auth.member)

const profile = reactive({
  nickname: '',
  schoolLevel: '고등학교',
  grade: '',
  targetLevel: '',
  dailyGoalCount: 5,
})
const profileSaving = ref(false)
const profileMessage = ref({ type: '', text: '' })

const gradeOptions = computed(() => GRADES_BY_SCHOOL[profile.schoolLevel] ?? [])

// 학교급이 바뀌어 고른 학년이 선택지에 없으면 다시 고르게 한다.
watch(
  () => profile.schoolLevel,
  () => {
    if (profile.grade && !gradeOptions.value.includes(profile.grade)) profile.grade = ''
  },
)

// 포커스가 빠질 때 필드별로 검사한다. (백엔드와 같은 규칙)
const profileValidation = useFormValidation(profile, {
  nickname: () => validateNickname(profile.nickname),
  dailyGoalCount: () => validateDailyGoalCount(profile.dailyGoalCount),
})

/* 닉네임 중복 확인: 입력을 멈추거나 포커스가 빠지면 확인한다. 현재 내 닉네임은 확인하지 않는다. */
const nicknameCheck = useAvailabilityCheck(checkNickname)
const isMyNickname = (nickname) => nickname.trim() === auth.member?.nickname

watch(
  () => profile.nickname,
  (nickname) => {
    if (validateNickname(nickname) || isMyNickname(nickname)) nicknameCheck.reset()
    else nicknameCheck.schedule(nickname.trim())
  },
)

function onNicknameBlur() {
  if (profileValidation.blur('nickname') && !isMyNickname(profile.nickname)) {
    nicknameCheck.run(profile.nickname.trim())
  }
}

const nicknameStatus = computed(() => {
  switch (nicknameCheck.status.value) {
    case 'checking':
      return { type: 'info', text: '확인 중…' }
    case 'available':
      return { type: 'success', text: '사용할 수 있는 닉네임이에요.' }
    case 'failed':
      return { type: 'info', text: '중복 여부를 확인하지 못했어요. 저장할 때 다시 확인할게요.' }
    default:
      return null
  }
})

const profileErrors = computed(() => ({
  ...profileValidation.errors.value,
  nickname:
    profileValidation.errors.value.nickname ||
    (nicknameCheck.status.value === 'taken' ? '이미 사용 중인 닉네임입니다.' : ''),
}))

const PROFILE_FIELD_ORDER = ['nickname', 'dailyGoalCount']

function resetProfileForm() {
  const m = auth.member
  if (!m) return
  profile.nickname = m.nickname
  profile.schoolLevel = m.schoolLevel
  profile.grade = m.grade ?? ''
  profile.targetLevel = m.targetLevel ?? ''
  profile.dailyGoalCount = m.dailyGoalCount
  profileValidation.reset()
  nicknameCheck.reset()
}

/** "되돌리기": 입력값과 함께 오류 · 결과 메시지도 지운다. */
function revertProfileForm() {
  resetProfileForm()
  profileMessage.value = { type: '', text: '' }
}

// 화면에 들어오면 저장된 정보로 먼저 채우고, 최신 정보를 받으면(profileReady) 다시 채운다.
onMounted(resetProfileForm)
watch(
  () => props.profileReady,
  (ready) => {
    if (ready) resetProfileForm()
  },
)

async function saveProfile() {
  if (!props.profileReady) return
  profileMessage.value = { type: '', text: '' }
  profileValidation.validateAll()

  const nickname = profile.nickname.trim()
  profileSaving.value = true
  if (!profileValidation.errors.value.nickname && !isMyNickname(nickname)) {
    await nicknameCheck.run(nickname)
  }
  const firstError = PROFILE_FIELD_ORDER.find((name) => profileErrors.value[name])
  if (firstError) {
    focusField(firstError)
    profileSaving.value = false
    return
  }

  try {
    const { data } = await updateMe({
      nickname,
      schoolLevel: profile.schoolLevel,
      // 비운 학년 · 학습 목표는 '' 로 보내 지운다. (서버가 NULL 로 저장 · null 을 보내면 기존 값이 남는다)
      grade: profile.grade,
      targetLevel: profile.targetLevel.trim(),
      dailyGoalCount: Number(profile.dailyGoalCount),
    })
    auth.member = data
    resetProfileForm()
    profileMessage.value = { type: 'success', text: '회원 정보가 수정되었어요.' }
  } catch (error) {
    const message = getErrorMessage(error, '수정하지 못했어요.')
    const field = getErrorField(error)
    if (field && profileValidation.setServerError(field, message)) {
      focusField(field)
    } else {
      profileMessage.value = { type: 'error', text: message }
    }
  } finally {
    profileSaving.value = false
  }
}

/* ───── 저장하지 않고 떠날 때 경고 ─────
 * 저장할 때 보내는 값(앞뒤 공백 제거 · 숫자)으로 서버 값과 비교한다. 최신 정보를 받기 전(폼 잠금)에는 묻지 않는다. */
const isDirty = computed(() => {
  const m = auth.member
  if (!props.profileReady || !m) return false
  return (
    profile.nickname.trim() !== m.nickname ||
    profile.schoolLevel !== m.schoolLevel ||
    profile.grade !== (m.grade ?? '') ||
    profile.targetLevel.trim() !== (m.targetLevel ?? '') ||
    Number(profile.dailyGoalCount) !== m.dailyGoalCount
  )
})

const LEAVE_MESSAGE =
  '저장하지 않은 프로필 변경 내용이 있어요.\n이동하면 입력한 내용이 사라져요. 그래도 이동할까요?'

function confirmLeave() {
  return !isDirty.value || window.confirm(LEAVE_MESSAGE)
}

// 다른 페이지로 이동
onBeforeRouteLeave(confirmLeave)
// 같은 마이페이지 안에서 다른 탭으로 전환 (탭은 ?tab= 쿼리라 경로는 그대로다)
onBeforeRouteUpdate((to) => (to.query.tab === 'profile' ? true : confirmLeave()))

// 새로고침 · 창 닫기: 브라우저가 자체 문구로 묻는다.
function onBeforeUnload(event) {
  if (!isDirty.value) return
  event.preventDefault()
  event.returnValue = ''
}
onMounted(() => window.addEventListener('beforeunload', onBeforeUnload))
onBeforeUnmount(() => window.removeEventListener('beforeunload', onBeforeUnload))
</script>

<template>
  <div v-if="member" class="card">
    <h2 class="section-title">
      프로필 · 학습 목표
      <span v-if="loading" class="loading-hint" role="status">불러오는 중…</span>
      <span v-else-if="isDirty" class="dirty-hint">저장하지 않은 변경 내용이 있어요</span>
    </h2>
    <form class="form" novalidate @submit.prevent="saveProfile">
      <fieldset class="form-lock" :disabled="!profileReady">
        <div class="form-row">
          <FormField id="email" v-slot="{ aria }" label="이메일">
            <input v-bind="aria" class="input" :value="member.email" disabled />
          </FormField>
          <FormField
            id="nickname"
            v-slot="{ aria, invalid }"
            label="닉네임"
            :error="profileErrors.nickname"
            :status="nicknameStatus"
          >
            <input
              v-bind="aria"
              v-model="profile.nickname"
              class="input"
              :class="{ invalid }"
              autocomplete="nickname"
              :maxlength="NICKNAME_MAX_LENGTH"
              @blur="onNicknameBlur"
            />
          </FormField>
        </div>

        <div class="form-row">
          <FormField id="schoolLevel" v-slot="{ aria }" label="학교급">
            <select v-bind="aria" v-model="profile.schoolLevel" class="input">
              <option v-for="level in SCHOOL_LEVELS" :key="level" :value="level">
                {{ level }}
              </option>
            </select>
          </FormField>
          <FormField id="grade" v-slot="{ aria }" label="학년" optional>
            <select v-bind="aria" v-model="profile.grade" class="input">
              <option value="">선택해 주세요</option>
              <option v-for="grade in gradeOptions" :key="grade" :value="grade">
                {{ grade }}
              </option>
            </select>
          </FormField>
        </div>

        <div class="form-row">
          <FormField id="targetLevel" v-slot="{ aria }" label="학습 목표" optional>
            <input
              v-bind="aria"
              v-model="profile.targetLevel"
              class="input"
              maxlength="100"
              placeholder="예: 내신 1등급"
            />
          </FormField>
          <FormField
            id="dailyGoalCount"
            v-slot="{ aria, invalid }"
            label="하루 목표 문항 수"
            :error="profileErrors.dailyGoalCount"
          >
            <input
              v-bind="aria"
              v-model.number="profile.dailyGoalCount"
              class="input"
              :class="{ invalid }"
              type="number"
              inputmode="numeric"
              min="1"
              max="100"
              @blur="profileValidation.blur('dailyGoalCount')"
            />
          </FormField>
        </div>

        <p
          v-if="profileMessage.text"
          class="alert"
          :class="profileMessage.type === 'success' ? 'alert-success' : 'alert-error'"
          role="status"
        >
          {{ profileMessage.text }}
        </p>

        <div class="actions">
          <button class="btn btn-secondary" type="button" @click="revertProfileForm">
            되돌리기
          </button>
          <button class="btn btn-primary" type="submit" :disabled="profileSaving">
            {{ profileSaving ? '저장 중…' : '저장' }}
          </button>
        </div>
      </fieldset>
    </form>
  </div>
</template>

<style scoped>
.section-title {
  font-size: 17px;
  margin-bottom: 16px;
}

.loading-hint,
.dirty-hint {
  margin-left: 8px;
  font-size: 13px;
  font-weight: 400;
  color: var(--color-text-sub);
}

.dirty-hint {
  color: var(--color-warn);
}

/* 폼 잠금용 fieldset: 기본 테두리 · 여백 없이 form 의 세로 배치를 그대로 따른다. */
.form-lock {
  display: contents;
  margin: 0;
  padding: 0;
  border: 0;
  min-width: 0;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

@media (max-width: 600px) {
  .form-row {
    grid-template-columns: 1fr;
  }
}
</style>
