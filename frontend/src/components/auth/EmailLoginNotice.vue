<script setup>
/**
 * 안내 문구 + "이메일로 로그인" 버튼 한 묶음. 버튼을 누르면 action 을 알린다.
 * (예: 같은 이메일의 탈퇴한 이메일 · 비밀번호 계정이 있어 Google 로 들어올 수 없을 때)
 */
defineProps({
  message: { type: String, required: true },
  actionLabel: { type: String, required: true },
})
defineEmits(['action'])
</script>

<template>
  <div class="alert alert-info notice" role="alert">
    <p class="text">{{ message }}</p>
    <button type="button" class="btn btn-secondary action" @click="$emit('action')">
      {{ actionLabel }}
    </button>
  </div>
</template>

<style scoped>
.notice {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
}

.text {
  margin: 0;
}

.action {
  height: 36px;
  padding: 0 14px;
  font-size: 14px;
}
</style>
