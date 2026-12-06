<script setup>
import { reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { getErrorMessage } from '@/utils/error'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const form = reactive({ email: '', password: '' })
const loading = ref(false)
const errorMessage = ref('')

async function onSubmit() {
  errorMessage.value = ''
  if (!form.email.trim() || !form.password) {
    errorMessage.value = '이메일과 비밀번호를 입력해 주세요.'
    return
  }

  loading.value = true
  try {
    await auth.login(form.email.trim(), form.password)
    // 로그인 전에 가려던 페이지가 있으면 그곳으로, 없으면 홈으로
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    router.replace(redirect.startsWith('/') ? redirect : '/')
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '로그인에 실패했어요.')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="card auth-card">
    <h1 class="page-title">로그인</h1>
    <p class="page-desc">Re:Solve 에 오신 것을 환영해요.</p>

    <p v-if="route.query.signup === 'done'" class="alert alert-success">
      회원가입이 완료되었어요. 로그인해 주세요.
    </p>

    <form class="form" novalidate @submit.prevent="onSubmit">
      <div class="field">
        <label for="email">이메일</label>
        <input
          id="email"
          v-model="form.email"
          class="input"
          type="email"
          autocomplete="email"
          placeholder="example@resolve.com"
        />
      </div>

      <div class="field">
        <label for="password">비밀번호</label>
        <input
          id="password"
          v-model="form.password"
          class="input"
          type="password"
          autocomplete="current-password"
          placeholder="비밀번호"
        />
      </div>

      <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

      <button class="btn btn-primary btn-block" type="submit" :disabled="loading">
        {{ loading ? '로그인 중…' : '로그인' }}
      </button>
    </form>

    <p class="footer-link">
      아직 회원이 아니신가요?
      <RouterLink :to="{ name: 'signup' }" class="text-link">회원가입</RouterLink>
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
