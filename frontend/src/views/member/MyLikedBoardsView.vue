<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getMyLikedBoards } from '@/api/board'
import BoardListItem from '@/components/board/BoardListItem.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { getErrorMessage } from '@/utils/error'

/** 내가 좋아요한 글 (좋아요한 최근순). 목록 한 줄은 커뮤니티 목록과 같은 BoardListItem 을 쓴다. */
const PAGE_SIZE = 20

const route = useRoute()
const router = useRouter()

// 페이지는 URL 쿼리에 둔다 → 상세에 갔다가 뒤로 와도 같은 페이지가 보인다.
const page = computed(() => (/^\d+$/.test(route.query.page ?? '') ? Number(route.query.page) : 0))

const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getMyLikedBoards({ page: page.value, size: PAGE_SIZE })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getErrorMessage(error, '좋아요한 글을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(page, load, { immediate: true })

function changePage(next) {
  router.push({ query: next === 0 ? {} : { page: next } })
  window.scrollTo({ top: 0 })
}
</script>

<template>
  <section class="likes-page">
    <div class="page-head">
      <RouterLink :to="{ name: 'mypage' }" class="back-link">← 마이페이지</RouterLink>
      <h1 class="page-title">좋아요한 글</h1>
      <p v-if="result" class="page-desc">
        모두 {{ result.totalElements }}개 · 최근에 좋아요한 순서예요.
      </p>
    </div>

    <div class="card list-card">
      <div v-if="loading" class="state-box">좋아요한 글을 불러오는 중…</div>

      <div v-else-if="errorMessage" class="state-box">
        <p>{{ errorMessage }}</p>
        <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
      </div>

      <div v-else-if="result.content.length === 0" class="state-box">
        <p>아직 좋아요한 글이 없어요. 마음에 드는 글에 ♥ 를 눌러 보세요!</p>
        <RouterLink :to="{ name: 'boards' }" class="btn btn-primary">커뮤니티 둘러보기</RouterLink>
      </div>

      <ul v-else class="board-list">
        <BoardListItem v-for="board in result.content" :key="board.boardId" :board="board" />
      </ul>
    </div>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />
  </section>
</template>

<style scoped>
.likes-page {
  max-width: 880px;
  margin: 0 auto;
}

.page-head {
  margin-bottom: 16px;
}

.back-link {
  font-size: 14px;
  color: var(--color-text-sub);
}

.list-card {
  padding: 0;
}

.board-list {
  margin: 0;
  padding: 0;
  list-style: none;
}
</style>
