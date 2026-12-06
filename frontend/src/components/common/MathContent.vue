<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import DOMPurify from 'dompurify'
import renderMathInElement from 'katex/contrib/auto-render'
import 'katex/dist/katex.min.css'

/**
 * 수학 콘텐츠 공통 렌더러 — LaTeX 수식($...$, $$...$$, \(...\), \[...\])과 HTML <table> 을 안전하게 보여준다.
 *
 * mode
 * - 'text' (기본): 사용자가 입력한 글(게시글 · 댓글). HTML 은 글자 그대로 보여주고 수식만 렌더링한다.
 * - 'html'       : 문제 본문 · 해설 · AI 피드백처럼 HTML(table 등)이 들어 있는 데이터. DOMPurify 로 위험한 태그를 제거한다.
 */
const props = defineProps({
  content: { type: String, default: '' },
  mode: { type: String, default: 'text' },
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

const safeHtml = computed(() => {
  const content = props.content ?? ''
  if (props.mode === 'html') {
    // 줄바꿈(\n)은 <br> 로 바꾸고, 스크립트 · 이벤트 속성 등은 제거한다. (table 의 style 속성은 유지)
    return DOMPurify.sanitize(content.replace(/\n/g, '<br>'), {
      FORBID_TAGS: ['style', 'form', 'input', 'button', 'iframe'],
    })
  }
  return escapeHtml(content).replace(/\n/g, '<br>')
})

function renderMath() {
  if (!el.value) return
  renderMathInElement(el.value, {
    delimiters: MATH_DELIMITERS,
    throwOnError: false, // 잘못된 수식은 빨간 원문으로 표시하고 화면은 깨지지 않게
    ignoredTags: ['script', 'noscript', 'style', 'textarea', 'pre', 'code'],
  })
}

onMounted(renderMath)
watch(safeHtml, () => nextTick(renderMath))
</script>

<template>
  <!-- eslint-disable-next-line vue/no-v-html -- DOMPurify / escapeHtml 로 정제된 HTML 만 넣는다 -->
  <div ref="el" class="math-content" v-html="safeHtml"></div>
</template>

<style scoped>
.math-content {
  line-height: 1.8;
  overflow-wrap: anywhere;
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

.math-content :deep(.katex-display) {
  margin: 12px 0;
  overflow-x: auto;
  overflow-y: hidden;
}
</style>
