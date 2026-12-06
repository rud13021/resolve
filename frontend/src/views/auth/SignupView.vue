<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { signup } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import { getErrorMessage } from '@/utils/error'
import {
  SCHOOL_LEVELS,
  GRADES_BY_SCHOOL,
  isReservedNickname,
  validateNewPassword,
} from '@/constants/member'

const auth = useAuthStore()
const router = useRouter()

const form = reactive({
  email: '',
  password: '',
  passwordConfirm: '',
  name: '',
  nickname: '',
  schoolLevel: '고등학교',
  grade: '1학년',
  targetLevel: '',
  dailyGoalCount: 5,
})
const errors = reactive({})
const loading = ref(false)
const errorMessage = ref('')

const gradeOptions = computed(() => GRADES_BY_SCHOOL[form.schoolLevel] ?? [])

// 학교급이 바뀌면 그 학교급에 없는 학년은 첫 번째 학년으로 맞춘다.
watch(
  () => form.schoolLevel,
  () => {
    if (!gradeOptions.value.includes(form.grade)) {
      form.grade = gradeOptions.value[0]
    }
  },
)

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/** 서버 검증과 같은 규칙으로 먼저 확인해 바로 안내한다. */
function validate() {
  Object.keys(errors).forEach((key) => delete errors[key])

  if (!EMAIL_PATTERN.test(form.email.trim())) errors.email = '이메일 형식이 올바르지 않습니다.'
  const passwordError = validateNewPassword(form.password)
  if (passwordError) errors.password = passwordError
  if (form.password !== form.passwordConfirm)
    errors.passwordConfirm = '비밀번호가 일치하지 않습니다.'
  if (!form.name.trim()) errors.name = '이름을 입력해 주세요.'
  const nicknameLength = form.nickname.trim().length
  if (nicknameLength < 2 || nicknameLength > 20)
    errors.nickname = '닉네임은 2~20자로 입력해 주세요.'
  else if (isReservedNickname(form.nickname)) errors.nickname = '사용할 수 없는 닉네임입니다.'
  const goal = Number(form.dailyGoalCount)
  if (!Number.isInteger(goal) || goal < 1 || goal > 100)
    errors.dailyGoalCount = '1~100 사이의 숫자로 입력해 주세요.'

  return Object.keys(errors).length === 0
}

async function onSubmit() {
  errorMessage.value = ''
  if (!validate()) return

  loading.value = true
  try {
    await signup({
      email: form.email.trim(),
      password: form.password,
      name: form.name.trim(),
      nickname: form.nickname.trim(),
      schoolLevel: form.schoolLevel,
      grade: form.grade,
      targetLevel: form.targetLevel.trim() || null,
      dailyGoalCount: Number(form.dailyGoalCount),
    })
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '회원가입에 실패했어요.')
    loading.value = false
    return
  }

  // 가입에 성공하면 바로 로그인한다. 자동 로그인만 실패하면 로그인 페이지로 안내한다.
  try {
    await auth.login(form.email.trim(), form.password)
    router.replace({ name: 'home' })
  } catch {
    router.replace({ name: 'login', query: { signup: 'done' } })
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="card auth-card">
    <h1 class="page-title">회원가입</h1>
    <p class="page-desc">학습 목표를 정하고 오답의 원인까지 함께 찾아봐요.</p>

    <form class="form" novalidate @submit.prevent="onSubmit">
      <div class="field">
        <label for="email">이메일<span class="required">*</span></label>
        <input
          id="email"
          v-model="form.email"
          class="input"
          :class="{ invalid: errors.email }"
          type="email"
          autocomplete="email"
          placeholder="example@resolve.com"
        />
        <span v-if="errors.email" class="field-error">{{ errors.email }}</span>
      </div>

      <div class="field">
        <label for="password">비밀번호<span class="required">*</span></label>
        <input
          id="password"
          v-model="form.password"
          class="input"
          :class="{ invalid: errors.password }"
          type="password"
          autocomplete="new-password"
          placeholder="8자 이상"
        />
        <span v-if="errors.password" class="field-error">{{ errors.password }}</span>
      </div>

      <div class="field">
        <label for="passwordConfirm">비밀번호 확인<span class="required">*</span></label>
        <input
          id="passwordConfirm"
          v-model="form.passwordConfirm"
          class="input"
          :class="{ invalid: errors.passwordConfirm }"
          type="password"
          autocomplete="new-password"
        />
        <span v-if="errors.passwordConfirm" class="field-error">{{ errors.passwordConfirm }}</span>
      </div>

      <div class="form-row">
        <div class="field">
          <label for="name">이름<span class="required">*</span></label>
          <input
            id="name"
            v-model="form.name"
            class="input"
            :class="{ invalid: errors.name }"
            autocomplete="name"
          />
          <span v-if="errors.name" class="field-error">{{ errors.name }}</span>
        </div>
        <div class="field">
          <label for="nickname">닉네임<span class="required">*</span></label>
          <input
            id="nickname"
            v-model="form.nickname"
            class="input"
            :class="{ invalid: errors.nickname }"
            placeholder="2~20자"
          />
          <span v-if="errors.nickname" class="field-error">{{ errors.nickname }}</span>
        </div>
      </div>

      <div class="form-row">
        <div class="field">
          <label for="schoolLevel">학교급<span class="required">*</span></label>
          <select id="schoolLevel" v-model="form.schoolLevel" class="input">
            <option v-for="level in SCHOOL_LEVELS" :key="level" :value="level">{{ level }}</option>
          </select>
        </div>
        <div class="field">
          <label for="grade">학년</label>
          <select id="grade" v-model="form.grade" class="input">
            <option v-for="grade in gradeOptions" :key="grade" :value="grade">{{ grade }}</option>
          </select>
        </div>
      </div>

      <div class="field">
        <label for="targetLevel">학습 목표</label>
        <input
          id="targetLevel"
          v-model="form.targetLevel"
          class="input"
          maxlength="100"
          placeholder="예: 내신 1등급, 미적분 기초 정복"
        />
      </div>

      <div class="field">
        <label for="dailyGoalCount">하루 목표 문항 수</label>
        <input
          id="dailyGoalCount"
          v-model.number="form.dailyGoalCount"
          class="input"
          :class="{ invalid: errors.dailyGoalCount }"
          type="number"
          min="1"
          max="100"
        />
        <span v-if="errors.dailyGoalCount" class="field-error">{{ errors.dailyGoalCount }}</span>
      </div>

      <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

      <button class="btn btn-primary btn-block" type="submit" :disabled="loading">
        {{ loading ? '가입 중…' : '회원가입' }}
      </button>
    </form>

    <p class="footer-link">
      이미 계정이 있으신가요?
      <RouterLink :to="{ name: 'login' }" class="text-link">로그인</RouterLink>
    </p>
  </section>
</template>

<style scoped>
.footer-link {
  margin: 20px 0 0;
  text-align: center;
  font-size: 14px;
  color: var(--color-text-sub);
}
</style>
