<script setup>
import { computed, ref, watch } from 'vue'
import { goalTypeOf } from '@/utils/challenge'

/**
 * 챌린지 배너 (설계 §15-3, FB2 권장안 A).
 * 이미지 주소가 있으면 그 이미지를, 비었거나 불러오지 못하면 유형별 기본 배너를 그린다.
 * 이미지 주소 규칙(https?:// 만, javascript: · data: 차단)은 서버 · 폼 검증이 맡고, 여기서는 표시만 한다.
 *   <ChallengeBanner :image-url="c.imageUrl" :goal-type="c.goalType" @load-error="..." />
 */
const props = defineProps({
  imageUrl: { type: String, default: '' },
  goalType: { type: String, default: 'SOLVE_COUNT' },
  /** 이미지가 없을 때도 기본 배너를 그릴지 (상세 헤더는 그리고, 폼 미리보기는 주소를 넣었을 때만 쓴다) */
  showFallback: { type: Boolean, default: true },
})
const emit = defineEmits(['load-error', 'loaded'])

const failed = ref(false)
watch(
  () => props.imageUrl,
  () => {
    failed.value = false
  },
)

const goal = computed(() => goalTypeOf(props.goalType))
const showImage = computed(() => !!props.imageUrl && !failed.value)

function onError() {
  failed.value = true
  emit('load-error')
}
</script>

<template>
  <img
    v-if="showImage"
    :src="imageUrl"
    alt=""
    class="banner-image"
    referrerpolicy="no-referrer"
    @error="onError"
    @load="emit('loaded')"
  />
  <div
    v-else-if="showFallback"
    class="banner-fallback"
    :class="`fallback-${goal.value.toLowerCase()}`"
    aria-hidden="true"
  >
    <span class="fallback-icon">{{ goal.icon }}</span>
    <span class="fallback-label">{{ goal.label }}</span>
  </div>
</template>

<style scoped>
.banner-image {
  display: block;
  width: 100%;
  max-height: 220px;
  object-fit: cover;
}

.banner-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  height: 120px;
  background: linear-gradient(120deg, #dbe4ff, var(--color-primary-soft));
  color: var(--color-primary);
}

.fallback-correct_count {
  background: linear-gradient(120deg, #c7f0dc, var(--color-success-bg));
  color: #047857;
}

.fallback-study_days {
  background: linear-gradient(120deg, #fde7b0, var(--color-warn-bg));
  color: #b45309;
}

.fallback-streak_solve {
  background: linear-gradient(120deg, #ffd8b8, #fff1e6);
  color: #c2410c;
}

.fallback-wrong_resolve {
  background: linear-gradient(120deg, #e4dcff, var(--color-ai-soft));
  color: #6d28d9;
}

.fallback-icon {
  font-size: 44px;
  line-height: 1;
}

.fallback-label {
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 0.02em;
  opacity: 0.85;
}

@media (max-width: 480px) {
  .banner-fallback {
    height: 88px;
  }

  .fallback-icon {
    font-size: 34px;
  }
}
</style>
