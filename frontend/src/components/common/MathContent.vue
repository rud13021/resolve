<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import DOMPurify from 'dompurify'
import renderMathInElement from 'katex/contrib/auto-render'
import 'katex/dist/katex.min.css'
import { IMAGE_MARKUP, communityImageSrc } from '@/api/communityImage'
import AppModal from '@/components/common/AppModal.vue'
import { KATEX_MACROS } from '@/constants/katex'

/**
 * 수학 콘텐츠 공통 렌더러 — LaTeX 수식($...$, $$...$$, \(...\), \[...\])과 HTML <table> 을 안전하게 보여준다.
 *
 * mode
 * - 'text' (기본): 사용자가 입력한 글(게시글 · 댓글). HTML 은 글자 그대로 보여주고 수식만 렌더링한다.
 * - 'html'       : 문제 본문 · 해설 · AI 피드백처럼 HTML(table 등)이 들어 있는 데이터. DOMPurify 로 위험한 태그를 제거한다.
 *
 * images (text 모드 전용): 게시글 · 댓글 본문의 이미지 표기 ![설명](/api/community/images/…) 를 <img> 로 보여 준다.
 * 우리 서버 이미지 경로만 바꾸고, 외부 주소 등 나머지는 글자 그대로 둔다. 누르면 크게 보고, 못 불러오면 안내 문구로 바꾼다.
 */
// 크게 보기 모달 때문에 뿌리 요소가 둘이 될 수 있어, class 등은 내용 요소에 직접 붙인다.
defineOptions({ inheritAttrs: false })

const props = defineProps({
  content: { type: String, default: '' },
  mode: { type: String, default: 'text' },
  inline: { type: Boolean, default: false },
  images: { type: Boolean, default: false },
})

const el = ref(null)

const MATH_DELIMITERS = [
  { left: '$$', right: '$$', display: true },
  { left: '\\[', right: '\\]', display: true },
  { left: '\\(', right: '\\)', display: false },
  { left: '$', right: '$', display: false },
]

function escapeHtml(text) {
  return text
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

/** 표기 하나 → 정해진 모양의 <img> 하나. 파일 이름은 정규식으로 [0-9a-f] · .jpg/.png 만 통과했고, 설명은 이스케이프한다. */
function imageTag(alt, fileName) {
  const label = escapeHtml(alt.trim() || '첨부 이미지')
  return `<img class="mc-image" src="${communityImageSrc(fileName)}" alt="${label}" loading="lazy" decoding="async" tabindex="0">`
}

/**
 * 원문을 이미지 표기 기준으로 나눠, 표기 사이 글자는 이스케이프하고 표기만 <img> 로 바꾼다.
 * (이스케이프하면 글자 수가 늘어나므로, 서버와 같은 "설명 100자" 규칙을 원문에 적용하려고 이스케이프 전에 나눈다)
 */
function escapeWithImages(content) {
  let html = ''
  let last = 0
  for (const match of content.matchAll(IMAGE_MARKUP)) {
    html += escapeHtml(content.slice(last, match.index)) + imageTag(match[1], match[2])
    last = match.index + match[0].length
  }
  return html + escapeHtml(content.slice(last))
}

const safeHtml = computed(() => {
  const content = props.content ?? ''
  if (props.mode === 'html') {
    return DOMPurify.sanitize(content.replace(/\n/g, '<br>'), {
      FORBID_TAGS: ['style', 'form', 'input', 'button', 'iframe'],
    })
  }
  if (props.inline) return escapeHtml(content)
  const escaped = props.images ? escapeWithImages(content) : escapeHtml(content)
  return escaped.replace(/\n/g, '<br>')
})

// 이미지 크게 보기
const zoom = ref(null)
const zoomOpen = computed({
  get: () => zoom.value !== null,
  set: (open) => {
    if (!open) zoom.value = null
  },
})

function openZoom(event) {
  const target = event.target
  if (
    !props.images ||
    !(target instanceof HTMLImageElement) ||
    !target.classList.contains('mc-image')
  )
    return
  zoom.value = { src: target.currentSrc || target.src, alt: target.alt }
}

/** 이미지를 못 불러오면(숨김 · 삭제 · 네트워크) 그 자리를 안내 문구로 바꾼다. error 는 버블링되지 않아 캡처 단계로 받는다. */
function onImageError(event) {
  const target = event.target
  if (!(target instanceof HTMLImageElement) || !target.classList.contains('mc-image')) return
  const notice = document.createElement('span')
  notice.className = 'mc-image-error'
  notice.textContent = '이미지를 불러오지 못했어요.'
  target.replaceWith(notice)
}

function renderMath() {
  if (!el.value) return
  renderMathInElement(el.value, {
    delimiters: MATH_DELIMITERS,
    macros: KATEX_MACROS,
    throwOnError: false,
    ignoredTags: ['script', 'noscript', 'style', 'textarea', 'pre', 'code'],
  })
}

onMounted(renderMath)
watch(safeHtml, () => nextTick(renderMath))
</script>

<template>
  <!-- eslint-disable-next-line vue/no-v-html -- DOMPurify / escapeHtml 로 정제된 HTML 만 넣는다 -->
  <span v-if="inline" ref="el" v-bind="$attrs" class="math-content math-inline" v-html="safeHtml" />
  <!-- eslint-disable-next-line vue/no-v-html -- DOMPurify / escapeHtml 로 정제된 HTML 만 넣는다 -->
  <div
    v-else
    ref="el"
    v-bind="$attrs"
    class="math-content"
    @click="openZoom"
    @keydown.enter="openZoom"
    @error.capture="onImageError"
    v-html="safeHtml"
  />
  <AppModal
    v-if="images && !inline"
    v-model:open="zoomOpen"
    title="이미지 크게 보기"
    class="image-zoom"
  >
    <img v-if="zoom" :src="zoom.src" :alt="zoom.alt" class="zoom-image" />
  </AppModal>
</template>

<style scoped>
.math-content {
  line-height: 1.8;
  overflow-wrap: anywhere;
}

.math-content.math-inline {
  display: inline;
  line-height: inherit;
}

.math-content :deep(table) {
  margin: 12px auto;
  border-collapse: collapse;
  font-size: 14px;
}

.math-content :deep(th),
.math-content :deep(td) {
  padding: 6px 12px;
  border: 1px solid var(--color-border);
}

.math-content :deep(.mc-image) {
  display: block;
  max-width: 100%;
  max-height: 480px;
  margin: 12px 0;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface-subtle);
  object-fit: contain;
  cursor: zoom-in;
}

.math-content :deep(.mc-image:focus-visible) {
  outline: 2px solid var(--color-primary);
  outline-offset: 2px;
}

.math-content :deep(.mc-image-error) {
  display: inline-block;
  margin: 8px 0;
  padding: 10px 14px;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius);
  color: var(--color-text-sub);
  font-size: 14px;
}

.image-zoom {
  width: min(1100px, calc(100vw - 32px));
}

.zoom-image {
  display: block;
  max-width: 100%;
  max-height: calc(100vh - 180px);
  margin: 0 auto;
  object-fit: contain;
}

.math-content :deep(.katex-display) {
  margin: 12px 0;
  overflow-x: auto;
  overflow-y: hidden;
}
</style>
