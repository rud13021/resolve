<script setup>
import { RouterLink } from 'vue-router'
import BoardTypeBadge from '@/components/board/BoardTypeBadge.vue'
import { formatRelative } from '@/utils/date'

/**
 * 게시글 목록의 한 줄 (커뮤니티 목록 · 내가 좋아요한 글이 함께 쓴다).
 * 부모의 <ul> 안에 그대로 넣는다.
 * @prop board BoardSummaryResponse { boardId, boardType, title, problemId, writer, viewCount, commentCount, likeCount, createdAt }
 */
defineProps({
  board: { type: Object, required: true },
})
</script>

<template>
  <li class="board-item">
    <RouterLink
      :to="{ name: 'board-detail', params: { boardId: board.boardId } }"
      class="board-link"
    >
      <span class="title-row">
        <BoardTypeBadge :type="board.boardType" />
        <span class="title">{{ board.title }}</span>
        <span
          v-if="board.commentCount > 0"
          class="comment-count"
          :title="`댓글 ${board.commentCount}개`"
        >
          [{{ board.commentCount }}]
        </span>
        <span v-if="board.likeCount > 0" class="like-count" :title="`좋아요 ${board.likeCount}개`">
          <span aria-hidden="true">♥</span>
          <span class="sr-only">좋아요</span>
          {{ board.likeCount }}
        </span>
      </span>
      <span class="meta">
        <span>{{ board.writer.nickname }}</span>
        <span>{{ formatRelative(board.createdAt) }}</span>
        <span>조회 {{ board.viewCount }}</span>
        <span v-if="board.problemId" class="problem-tag">문제 #{{ board.problemId }}</span>
      </span>
    </RouterLink>
  </li>
</template>

<style scoped>
.board-item + .board-item {
  border-top: 1px solid var(--color-border);
}

.board-link {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 20px;
}

.board-link:hover {
  background: var(--color-bg);
}

.title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.title {
  overflow: hidden;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.comment-count {
  flex-shrink: 0;
  color: var(--color-primary);
  font-size: 14px;
  font-weight: 700;
}

.like-count {
  flex-shrink: 0;
  color: var(--color-danger);
  font-size: 13px;
  font-weight: 700;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}

.meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.problem-tag {
  color: var(--color-primary);
}
</style>
