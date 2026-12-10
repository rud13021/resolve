<script setup>
import { computed, ref } from 'vue'

const rawChannel = (import.meta.env.VITE_KAKAO_CHANNEL_ID || '').trim()
const showGuide = ref(false)

const chatUrl = computed(() => {
  if (!rawChannel || rawChannel.includes('여기에_채널ID')) return ''
  if (rawChannel.startsWith('http://') || rawChannel.startsWith('https://')) {
    const cleaned = rawChannel.replace(/\/+$/, '')
    return cleaned.endsWith('/chat') ? cleaned : `${cleaned}/chat`
  }
  const normalizedId = rawChannel.startsWith('_') ? rawChannel : `_${rawChannel}`
  return `https://pf.kakao.com/${normalizedId}/chat`
})

function toggleGuide() {
  showGuide.value = !showGuide.value
}
</script>

<template>
  <div class="kakao-floating-wrap">
    <!-- 채널 ID 미설정 시 안내 팝오버 (팀원 PC 방어용) -->
    <div v-if="showGuide && !chatUrl" class="kakao-guide-popover" role="status">
      <div class="guide-head">
        <strong>1:1 상담 채널 준비 중</strong>
        <button type="button" class="guide-close" aria-label="닫기" @click="showGuide = false">
          ×
        </button>
      </div>
      <p>
        <code>frontend/.env.development</code>에 <code>VITE_KAKAO_CHANNEL_ID</code>를 설정하면
        카카오톡 1:1 상담창이 바로 열립니다.
      </p>
    </div>

    <!-- 채널 ID 설정 완료 시: 팝업 차단 없는 직접 링크 -->
    <a v-if="chatUrl" :href="chatUrl" target="_blank" rel="noopener noreferrer" class="kakao-fab"
      aria-label="카카오톡 1:1 상담하기" title="카카오톡 1:1 상담하기">
      <span class="kakao-icon" aria-hidden="true">
        <svg viewBox="0 0 24 24" fill="currentColor">
          <path
            d="M12 3C6.477 3 2 6.463 2 10.735c0 2.752 1.828 5.166 4.585 6.535l-1.167 4.287a.4.4 0 0 0 .604.442l4.985-3.32c.327.032.658.05.993.05 5.523 0 10-3.463 10-7.735S17.523 3 12 3z" />
        </svg>
      </span>
      <span class="kakao-label">1:1 상담</span>
    </a>

    <!-- 채널 ID 미설정 시: 안내 토글 버튼 -->
    <button v-else type="button" class="kakao-fab" aria-label="카카오톡 1:1 상담 안내" @click="toggleGuide">
      <span class="kakao-icon" aria-hidden="true">
        <svg viewBox="0 0 24 24" fill="currentColor">
          <path
            d="M12 3C6.477 3 2 6.463 2 10.735c0 2.752 1.828 5.166 4.585 6.535l-1.167 4.287a.4.4 0 0 0 .604.442l4.985-3.32c.327.032.658.05.993.05 5.523 0 10-3.463 10-7.735S17.523 3 12 3z" />
        </svg>
      </span>
      <span class="kakao-label">1:1 상담</span>
    </button>
  </div>
</template>

<style scoped>
.kakao-floating-wrap {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 900;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 10px;
}

.kakao-fab {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 50px;
  padding: 0 18px 0 15px;
  border: 1px solid rgba(25, 25, 25, 0.1);
  border-radius: 999px;
  background-color: #fee500;
  color: #191919;
  font-size: 14px;
  font-weight: 800;
  letter-spacing: -0.02em;
  text-decoration: none;
  cursor: pointer;
  box-shadow: 0 8px 22px rgba(15, 23, 42, 0.16);
  transition:
    transform 0.18s ease,
    box-shadow 0.18s ease,
    background-color 0.18s ease;
}

.kakao-fab:hover {
  transform: translateY(-2px);
  background-color: #f6dc00;
  box-shadow: 0 12px 26px rgba(15, 23, 42, 0.22);
}

.kakao-fab:active {
  transform: translateY(0);
}

.kakao-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
}

.kakao-icon svg {
  width: 22px;
  height: 22px;
}

.kakao-guide-popover {
  width: 270px;
  padding: 14px 16px;
  border: 1px solid var(--color-border, #e2e8f0);
  border-radius: 14px;
  background: #ffffff;
  color: var(--color-text, #0f172a);
  font-size: 12.5px;
  line-height: 1.55;
  box-shadow: 0 12px 28px rgba(15, 23, 42, 0.16);
}

.guide-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 6px;
  font-size: 13px;
}

.guide-close {
  border: none;
  background: transparent;
  color: var(--color-text-muted, #64748b);
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
  padding: 0 2px;
}

.kakao-guide-popover p {
  margin: 0;
  color: var(--color-text-sub, #475569);
}

.kakao-guide-popover code {
  padding: 1px 5px;
  border-radius: 5px;
  background: #f1f5f9;
  font-size: 11.5px;
  color: #1e293b;
}

/* 모바일: 하단 5탭 고정 내비게이션 위로 띄우고 원형 컴팩트 버튼으로 전환 */
@media (max-width: 720px) {
  .kakao-floating-wrap {
    right: 16px;
    bottom: 84px;
  }

  .kakao-fab {
    width: 50px;
    height: 50px;
    padding: 0;
    justify-content: center;
  }

  .kakao-label {
    display: none;
  }
}

/* 시험지 인쇄 / PDF 저장 시 숨김 */
@media print {
  .kakao-floating-wrap {
    display: none !important;
  }
}
</style>
