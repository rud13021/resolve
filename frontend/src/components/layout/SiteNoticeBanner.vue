<script setup>
import { computed, onMounted, ref } from 'vue'
import { getSiteNotices } from '@/api/siteNotice'

/**
 * 서비스 공지 배너 (F1334). 관리자가 정한 기간에만 일반 화면 상단에 뜬다. (관리자 화면에는 없다)
 * 닫은 배너는 이 브라우저에서 다시 보이지 않는다 (noticeId 를 localStorage 에 둔다).
 * 문구는 텍스트로만 그린다. 불러오지 못하면 조용히 아무것도 보이지 않는다.
 */
const STORAGE_KEY = 'resolve.dismissedSiteNotices'
const MAX_REMEMBERED = 50

function readDismissed() {
  try {
    const value = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '[]')
    return Array.isArray(value) ? value.filter((id) => Number.isInteger(id)) : []
  } catch {
    return []
  }
}

const notices = ref([])
const dismissed = ref(readDismissed())
const visible = computed(() => notices.value.filter((n) => !dismissed.value.includes(n.noticeId)))

onMounted(async () => {
  try {
    const { data } = await getSiteNotices()
    notices.value = Array.isArray(data) ? data : []
  } catch {
    notices.value = []
  }
})

function dismiss(noticeId) {
  dismissed.value = [...dismissed.value, noticeId].slice(-MAX_REMEMBERED)
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(dismissed.value))
  } catch {
    // 저장소를 못 쓰면 이번 화면에서만 닫는다
  }
}
</script>

<template>
  <div v-if="visible.length" class="site-notices">
    <div
      v-for="notice in visible"
      :key="notice.noticeId"
      class="site-notice"
      :class="`level-${notice.level}`"
      :role="notice.level === 'WARNING' ? 'alert' : 'status'"
    >
      <span class="icon" aria-hidden="true">{{ notice.level === 'WARNING' ? '!' : 'i' }}</span>
      <p class="message">{{ notice.message }}</p>
      <button type="button" class="close" aria-label="공지 닫기" @click="dismiss(notice.noticeId)">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2">
          <path d="M6 6l12 12M18 6L6 18" stroke-linecap="round" />
        </svg>
      </button>
    </div>
  </div>
</template>

<style scoped>
.site-notice {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 20px;
  border-bottom: 1px solid var(--color-primary-border);
  background: var(--color-primary-soft);
  color: var(--color-text);
  font-size: 14px;
}

.site-notice.level-WARNING {
  border-bottom-color: var(--color-warn);
  background: var(--color-warn-bg);
}

.icon {
  display: inline-grid;
  flex-shrink: 0;
  place-items: center;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: var(--color-primary);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
}

.level-WARNING .icon {
  background: var(--color-warn);
}

.message {
  flex: 1;
  max-width: var(--content-width);
  margin: 0 auto;
  overflow-wrap: anywhere;
}

.close {
  display: inline-grid;
  flex-shrink: 0;
  place-items: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: none;
  color: var(--color-text-sub);
  cursor: pointer;
}

.close:hover {
  background: var(--color-surface-subtle);
  color: var(--color-text);
}

.close svg {
  width: 16px;
  height: 16px;
}
</style>
