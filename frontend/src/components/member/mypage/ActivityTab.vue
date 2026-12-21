<script setup>
import { nextTick, onBeforeUnmount, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import StudySummaryCard from '@/components/member/mypage/StudySummaryCard.vue'
import ShortcutLinks from '@/components/member/mypage/ShortcutLinks.vue'
import JoinedChallengesCard from '@/components/member/mypage/JoinedChallengesCard.vue'
import MyBoardsCard from '@/components/member/mypage/MyBoardsCard.vue'
import MyCommentsCard from '@/components/member/mypage/MyCommentsCard.vue'

/**
 * 마이페이지 "내 활동" 탭. 영역마다 따로 불러오므로 한 곳이 실패해도 나머지는 보인다.
 * ?section=boards|comments 로 들어오면(요약 카드의 숫자를 누르면) 그 목록으로 스크롤한다.
 * 위쪽 카드들이 불러오면서 높이가 바뀌므로, 카드마다 첫 불러오기가 끝날 때(settled) 위치를 다시 맞춘다.
 * 그 사이 사용자가 직접 스크롤하면 더는 맞추지 않는다. 다시 맞출 때는 애니메이션 없이 바로 옮긴다.
 * (main.css 의 scroll-behavior: smooth 때문에 'auto' 는 부드러운 스크롤이 되어 여러 번 겹친다)
 */
const SECTION_IDS = { boards: 'my-boards', comments: 'my-comments' }
const CARD_COUNT = 4

const route = useRoute()
let settledCount = 0
let following = false

function scrollToSection(behavior = 'smooth') {
  const id = SECTION_IDS[route.query.section]
  if (!id) return
  document.getElementById(id)?.scrollIntoView({ behavior, block: 'start' })
}

function stopFollowing() {
  following = false
}

function onCardSettled() {
  settledCount += 1
  if (following) scrollToSection('instant')
  if (settledCount >= CARD_COUNT) stopFollowing()
}

onMounted(async () => {
  if (!SECTION_IDS[route.query.section]) return
  following = true
  window.addEventListener('wheel', stopFollowing, { passive: true, once: true })
  window.addEventListener('touchmove', stopFollowing, { passive: true, once: true })
  await nextTick()
  scrollToSection('instant')
})

onBeforeUnmount(() => {
  window.removeEventListener('wheel', stopFollowing)
  window.removeEventListener('touchmove', stopFollowing)
})

// 이미 내 활동 탭에서 다른 목록 숫자를 누른 경우 (카드는 다 불러온 상태)
watch(
  () => route.query.section,
  async () => {
    await nextTick()
    scrollToSection()
  },
)
</script>

<template>
  <StudySummaryCard @settled="onCardSettled" />
  <ShortcutLinks />
  <JoinedChallengesCard @settled="onCardSettled" />
  <section id="my-boards" class="anchor" aria-label="내가 쓴 글">
    <MyBoardsCard @settled="onCardSettled" />
  </section>
  <section id="my-comments" class="anchor" aria-label="내가 쓴 댓글">
    <MyCommentsCard @settled="onCardSettled" />
  </section>
</template>

<style scoped>
/* 상단 고정 헤더에 가리지 않게 스크롤 위치를 조금 내린다. */
.anchor {
  scroll-margin-top: 88px;
}
</style>
