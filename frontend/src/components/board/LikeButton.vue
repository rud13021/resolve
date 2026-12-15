<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { likeBoard, unlikeBoard } from '@/api/board'
import { useAuthStore } from '@/stores/auth'
import { getErrorCode, getErrorMessage } from '@/utils/error'

/**
 * 게시글 좋아요 토글 버튼.
 * - 누르면 화면을 먼저 바꾸고(낙관적 업데이트), 서버가 돌려준 좋아요 수로 다시 맞춘다.
 * - 실패하면 원래 상태로 되돌리고 안내 문구를 보여 준다.
 *   단, 서버가 "이미 좋아요함(ALREADY_LIKED) / 좋아요 안 함(LIKE_NOT_FOUND)" 이라고 하면 화면이 예전 상태였던 것이므로
 *   (다른 탭 · 기기에서 누른 경우) 되돌리지 않고 서버 상태로 맞춘다. 그래야 다시 눌렀을 때 같은 오류가 반복되지 않는다.
 * - 처리 중에는 다시 누를 수 없다. 로그인하지 않았으면 로그인 페이지로 보낸다.
 * - 성공하면 change 이벤트로 { liked, likeCount } (서버 값)를 알린다.
 */
const props = defineProps({
  boardId: { type: Number, required: true },
  liked: { type: Boolean, default: false },
  count: { type: Number, default: 0 },
})
const emit = defineEmits(['change'])

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const currentLiked = ref(props.liked)
const currentCount = ref(props.count)
const pending = ref(false)
const errorMessage = ref('')

// 부모가 새로 불러온 값으로 맞춘다. (처리 중에는 화면에 먼저 바꾼 값을 유지한다)
watch(
  () => [props.liked, props.count],
  ([liked, count]) => {
    if (pending.value) return
    currentLiked.value = liked
    currentCount.value = count
  },
)

async function toggle() {
  if (pending.value) return
  if (!auth.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: route.fullPath, reason: 'required' } })
    return
  }

  const previous = { liked: currentLiked.value, count: currentCount.value }
  const nextLiked = !previous.liked
  currentLiked.value = nextLiked
  currentCount.value = Math.max(0, previous.count + (nextLiked ? 1 : -1))
  errorMessage.value = ''
  pending.value = true
  try {
    const { data } = nextLiked ? await likeBoard(props.boardId) : await unlikeBoard(props.boardId)
    currentLiked.value = data.liked
    currentCount.value = data.likeCount
    emit('change', { liked: data.liked, likeCount: data.likeCount })
  } catch (error) {
    const code = getErrorCode(error)
    if ((nextLiked && code === 'ALREADY_LIKED') || (!nextLiked && code === 'LIKE_NOT_FOUND')) {
      // 서버는 이미 바라던 상태다. 좋아요 수는 서버가 주지 않으므로 화면에 먼저 바꾼 값을 그대로 둔다.
      emit('change', { liked: nextLiked, likeCount: currentCount.value })
      return
    }
    currentLiked.value = previous.liked
    currentCount.value = previous.count
    errorMessage.value = getErrorMessage(
      error,
      nextLiked ? '좋아요를 누르지 못했어요.' : '좋아요를 취소하지 못했어요.',
    )
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <div class="like">
    <button
      type="button"
      class="like-btn"
      :class="{ liked: currentLiked }"
      :aria-pressed="currentLiked"
      :aria-busy="pending"
      :aria-label="`좋아요 ${currentCount}개${currentLiked ? ', 누른 상태' : ''}`"
      :disabled="pending"
      @click="toggle"
    >
      <span class="heart" aria-hidden="true">{{ currentLiked ? '♥' : '♡' }}</span>
      <span class="label" aria-hidden="true">좋아요</span>
      <span class="count" aria-hidden="true">{{ currentCount }}</span>
    </button>
    <p v-if="errorMessage" class="like-error" role="alert">{{ errorMessage }}</p>
  </div>
</template>

<style scoped>
.like {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.like-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 40px;
  padding: 0 18px;
  border: 1px solid var(--color-border-strong);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition:
    border-color 0.15s,
    background-color 0.15s,
    color 0.15s;
}

.like-btn:hover:not(:disabled) {
  border-color: var(--color-danger);
  color: var(--color-danger);
}

.like-btn.liked {
  border-color: var(--color-danger);
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.like-btn:disabled {
  cursor: progress;
  opacity: 0.8;
}

.like-btn:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: 2px;
}

.heart {
  font-size: 18px;
  line-height: 1;
}

.count {
  min-width: 1ch;
  font-variant-numeric: tabular-nums;
}

.like-error {
  margin: 0;
  font-size: 13px;
  color: var(--color-danger);
}
</style>
