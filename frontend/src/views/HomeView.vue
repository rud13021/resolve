<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

// 가입 직후(?welcome=1)에만 환영 메시지를 보여 준다. 새로고침하면 다시 뜨지 않게 쿼리는 바로 지운다.
const welcome = ref(false)

onMounted(() => {
  if (route.query.welcome && auth.isLoggedIn) {
    welcome.value = true
    router.replace({ name: 'home' })
  }
})
</script>

<template>
  <section>
    <p v-if="welcome" class="alert alert-success welcome" role="status">
      {{ auth.member?.nickname ? `${auth.member.nickname}님, ` : '' }}가입을 환영해요! 이제 오답의
      원인을 함께 찾아봐요.
    </p>
    <h1>Re:Solve</h1>
    <p class="placeholder">오답의 원인이 되는 선수 개념까지 추적하는 수학 학습 플랫폼</p>
  </section>
</template>

<style scoped>
.welcome {
  margin: 0 0 20px;
}

.placeholder {
  color: var(--color-text-sub);
}
</style>
