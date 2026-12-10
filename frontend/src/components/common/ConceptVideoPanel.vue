<script setup>
import { computed, ref, watch } from 'vue'
import {
  cleanConceptKeyword,
  getKhanAcademySearchUrl,
  getYouTubeEmbedUrl,
  getYouTubeSearchUrl,
  hasYouTubeApiKey,
  resolveConceptVideo,
} from '@/utils/conceptVideo'

const props = defineProps({
  /** { conceptId, name, semester } */
  concept: { type: Object, default: null },
})

const loading = ref(false)
const videoData = ref(null)
const showPlayer = ref(false)
let reqSeq = 0

const cleanName = computed(() => cleanConceptKeyword(props.concept?.name || ''))

async function loadVideo(concept) {
  const currentReq = ++reqSeq
  videoData.value = null
  showPlayer.value = false

  if (!concept?.name) return
  loading.value = true
  try {
    const found = await resolveConceptVideo(concept)
    if (currentReq !== reqSeq) return
    videoData.value = found
  } finally {
    if (currentReq === reqSeq) {
      loading.value = false
    }
  }
}

watch(
  () => [props.concept?.conceptId, props.concept?.name, props.concept?.semester],
  () => {
    loadVideo(props.concept)
  },
  { immediate: true },
)
</script>

<template>
  <div v-if="concept && cleanName" class="video-panel">
    <div class="video-head">
      <div class="video-title-wrap">
        <span class="video-kicker">CONCEPT VIDEO</span>
        <strong class="video-heading">‘{{ cleanName }}’ 개념 영상 학습</strong>
      </div>

      <div class="video-links">
        <a :href="getKhanAcademySearchUrl(concept.name)" target="_blank" rel="noopener noreferrer"
          class="vlink vlink-khan">
          칸아카데미 한국어 ↗
        </a>
        <a :href="getYouTubeSearchUrl(concept.name, concept.semester)" target="_blank" rel="noopener noreferrer"
          class="vlink vlink-yt">
          유튜브 강의 검색 ↗
        </a>
      </div>
    </div>

    <div v-if="loading" class="video-status">
      관련 개념 강의를 찾고 있어요...
    </div>

    <div v-else-if="videoData" class="video-embed-box">
      <div class="embed-bar">
        <div class="embed-info">
          <span class="embed-channel">{{ videoData.channelTitle }}</span>
          <span class="embed-title">{{ videoData.title }}</span>
        </div>
        <button type="button" class="btn btn-primary btn-sm" @click="showPlayer = !showPlayer">
          {{ showPlayer ? '영상 접기' : '바로 영상 재생 ▶' }}
        </button>
      </div>

      <div v-if="showPlayer" class="iframe-wrap">
        <iframe :src="getYouTubeEmbedUrl(videoData.videoId)" :title="videoData.title" frameborder="0"
          allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
          allowfullscreen loading="lazy" />
      </div>
    </div>

    <p v-else class="video-fallback-tip">
      위 버튼을 누르면 <strong>칸아카데미 한국어</strong> 또는 <strong>유튜브</strong>에서
      ‘{{ cleanName }}’ 핵심 강의를 바로 시청할 수 있어요.
      <span v-if="!hasYouTubeApiKey()">
        (<code>VITE_YOUTUBE_API_KEY</code>를 설정하면 화면 안에서 바로 영상이 재생됩니다.)
      </span>
    </p>
  </div>
</template>

<style scoped>
.video-panel {
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: var(--color-bg);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.video-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.video-title-wrap {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.video-kicker {
  font-size: 10.5px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-primary);
}

.video-heading {
  font-size: 14px;
  color: var(--color-text);
}

.video-links {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.vlink {
  display: inline-flex;
  align-items: center;
  padding: 6px 12px;
  border-radius: 8px;
  font-size: 12px;
  font-weight: 700;
  text-decoration: none;
  transition: transform 0.12s ease, opacity 0.12s ease;
}

.vlink:hover {
  transform: translateY(-1px);
  opacity: 0.92;
}

.vlink-khan {
  background: #1865f2;
  color: #ffffff;
}

.vlink-yt {
  background: #ffffff;
  color: #dc2626;
  border: 1px solid #fecaca;
}

.video-status,
.video-fallback-tip {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.55;
  color: var(--color-text-sub);
}

.video-fallback-tip code {
  padding: 1px 5px;
  border-radius: 4px;
  background: #e2e8f0;
  font-size: 11.5px;
}

.video-embed-box {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
}

.embed-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.embed-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.embed-channel {
  font-size: 11px;
  font-weight: 700;
  color: var(--color-primary);
}

.embed-title {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-text);
}

.iframe-wrap {
  position: relative;
  width: 100%;
  padding-top: 56.25%;
  border-radius: 10px;
  overflow: hidden;
  background: #0f172a;
}

.iframe-wrap iframe {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.btn-sm {
  height: 34px;
  padding: 0 12px;
  font-size: 13px;
  white-space: nowrap;
}

@media (max-width: 640px) {

  .video-links,
  .vlink {
    width: 100%;
    justify-content: center;
  }
}
</style>
