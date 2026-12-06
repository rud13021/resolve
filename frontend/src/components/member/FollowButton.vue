<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { follow, unfollow } from '@/api/follow'
import { useAuthStore } from '@/stores/auth'
import { getErrorMessage } from '@/utils/error'

/**
 * 팔로우 / 팔로잉(취소) 토글 버튼.
 * - 로그인하지 않았으면 로그인 페이지로 보낸다.
 * - 성공하면 change 이벤트로 새 상태(true = 팔로우 중)를 알린다.
 */
const props = defineProps({
  memberId: { type: Number, required: true },
  following: { type: Boolean, default: false },
  size: { type: String, default: 'md' }, // 'md' | 'sm'
})
const emit = defineEmits(['change', 'error'])

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const pending = ref(false)
const hovering = ref(false)

async function toggle() {
  if (!auth.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  pending.value = true
  try {
    if (props.following) {
      await unfollow(props.memberId)
      emit('change', false)
    } else {
      await follow(props.memberId)
      emit('change', true)
    }
  } catch (error) {
    emit('error', getErrorMessage(error, '팔로우 상태를 바꾸지 못했어요.'))
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <button
    type="button"
    class="btn follow-btn"
    :class="[following ? 'btn-secondary' : 'btn-primary', `follow-btn-${size}`]"
    :disabled="pending"
    @click="toggle"
    @mouseenter="hovering = true"
    @mouseleave="hovering = false"
  >
    <template v-if="pending">…</template>
    <template v-else-if="following">{{ hovering ? '팔로우 취소' : '팔로잉' }}</template>
    <template v-else>팔로우</template>
  </button>
</template>

<style scoped>
.follow-btn {
  min-width: 96px;
}

.follow-btn-sm {
  height: 34px;
  min-width: 84px;
  padding: 0 12px;
  font-size: 14px;
}
</style>
