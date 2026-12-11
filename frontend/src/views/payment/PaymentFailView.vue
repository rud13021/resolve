<script setup>
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'

const route = useRoute()
const errorCode = computed(() => String(route.query.code || ''))
const errorMessage = computed(
  () => String(route.query.message || '결제가 취소되었거나 완료되지 않았습니다.'),
)
</script>

<template>
  <section class="pay-fail-page">
    <article class="card fail-box">
      <span class="icon-circle">!</span>
      <h1>결제가 완료되지 않았습니다</h1>
      <p class="fail-msg">{{ errorMessage }}</p>
      <p v-if="errorCode" class="fail-code">오류 코드: {{ errorCode }}</p>

      <div class="btn-row">
        <RouterLink :to="{ name: 'pricing' }" class="btn btn-primary">다시 시도하기</RouterLink>
        <RouterLink :to="{ name: 'home' }" class="btn btn-secondary">홈으로 이동</RouterLink>
      </div>
    </article>
  </section>
</template>

<style scoped>
.pay-fail-page {
  max-width: 540px;
  margin: 32px auto;
}

.fail-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 10px;
  padding: 36px 24px;
  border-color: #fecaca;
}

.icon-circle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 54px;
  height: 54px;
  border-radius: 50%;
  background: var(--color-danger);
  color: #ffffff;
  font-size: 26px;
  font-weight: 900;
}

.fail-box h1 {
  margin: 4px 0 0;
  font-size: 21px;
  font-weight: 800;
}

.fail-msg {
  margin: 0;
  font-size: 14.5px;
  color: var(--color-text-sub);
}

.fail-code {
  margin: 0;
  font-size: 12.5px;
  color: var(--color-text-muted);
}

.btn-row {
  display: flex;
  gap: 8px;
  margin-top: 10px;
}
</style>
