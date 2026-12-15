<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import katex from 'katex'
import 'katex/dist/katex.min.css'
import { useMathInsert } from '@/composables/useMathInsert'
import { KATEX_MACROS } from '@/constants/katex'
import {
  COMPACT_TEMPLATE_IDS,
  MATH_TEMPLATE_GROUPS,
  MATH_TEMPLATES_BY_ID,
} from '@/constants/mathTemplates'

/**
 * 수식 템플릿 툴바. 버튼을 누르면 대상 textarea 의 커서 위치에 수식을 넣고 첫 빈칸(□)을 선택한다.
 * 게시판 코드에 의존하지 않으므로 다른 textarea(오답노트 메모 등)에도 붙일 수 있다.
 *
 *   <MathToolbar target="content" />                 // textarea id
 *   <MathToolbar :target="commentEl" compact />      // textarea 요소(템플릿에서 ref 를 넘기면 요소로 풀린다)
 *
 * Tab 으로 빈칸을 옮기려면 textarea 에 useMathInsert(...).onKeydown 을 따로 연결한다.
 * compact: 자주 쓰는 8개 + "더보기"(누르면 전체 그룹 탭이 펼쳐진다). 댓글처럼 좁은 곳에 쓴다.
 */
const props = defineProps({
  target: { type: [String, Object], default: null },
  compact: { type: Boolean, default: false },
})

function resolveTarget() {
  const target = props.target
  if (!target) return null
  if (typeof target === 'string') return document.getElementById(target)
  if (target instanceof HTMLElement) return target
  return target.value ?? null // 템플릿 밖에서 ref 객체를 그대로 넘긴 경우
}

const { insert, focusNextSlot } = useMathInsert(resolveTarget)

// 버튼 모양: 상수 템플릿의 preview 만 렌더링하므로 사용자 입력이 섞이지 않는다.
const previewHtml = Object.fromEntries(
  Object.values(MATH_TEMPLATES_BY_ID).map((item) => [
    item.id,
    katex.renderToString(item.preview, { throwOnError: false, macros: { ...KATEX_MACROS } }),
  ]),
)

const expanded = ref(!props.compact)
const activeKey = ref(MATH_TEMPLATE_GROUPS[0].key)
const activeGroup = computed(
  () =>
    MATH_TEMPLATE_GROUPS.find((group) => group.key === activeKey.value) ?? MATH_TEMPLATE_GROUPS[0],
)
const compactItems = COMPACT_TEMPLATE_IDS.map((id) => MATH_TEMPLATES_BY_ID[id])
const visibleItems = computed(() => (expanded.value ? activeGroup.value.items : compactItems))

const message = ref('')
let messageTimer = null
function showMessage(text) {
  message.value = text
  clearTimeout(messageTimer)
  messageTimer = setTimeout(() => (message.value = ''), 3000)
}
onBeforeUnmount(() => clearTimeout(messageTimer))

function onInsert(item) {
  const result = insert(item.latex)
  if (result.message) showMessage(result.message)
  else message.value = ''
}

function onNextSlot() {
  if (!focusNextSlot()) showMessage('채울 빈칸(□)이 없어요.')
}

const title = (item) => `${item.label} — ${item.latex.trim()}`
</script>

<template>
  <div class="math-toolbar" :class="{ compact }" role="toolbar" aria-label="수식 넣기">
    <div v-if="expanded" class="group-tabs" role="tablist" aria-label="수식 종류">
      <button
        v-for="group in MATH_TEMPLATE_GROUPS"
        :key="group.key"
        type="button"
        role="tab"
        class="group-tab"
        :class="{ active: group.key === activeKey }"
        :aria-selected="group.key === activeKey"
        @mousedown.prevent
        @click="activeKey = group.key"
      >
        {{ group.label }}
      </button>
    </div>

    <div class="button-row">
      <div class="buttons" :role="expanded ? 'tabpanel' : undefined">
        <button
          v-for="item in visibleItems"
          :key="item.id"
          type="button"
          class="math-btn"
          :aria-label="`${item.label} 넣기`"
          :title="title(item)"
          @mousedown.prevent
          @click="onInsert(item)"
        >
          <!-- eslint-disable-next-line vue/no-v-html -- 상수 템플릿(mathTemplates.js)의 preview 를 KaTeX 로 렌더링한 HTML 만 넣는다 -->
          <span class="math-btn-face" aria-hidden="true" v-html="previewHtml[item.id]" />
        </button>
        <button
          v-if="compact"
          type="button"
          class="tool-btn"
          :aria-expanded="expanded"
          @mousedown.prevent
          @click="expanded = !expanded"
        >
          {{ expanded ? '접기' : '더보기' }}
        </button>
      </div>
      <button
        type="button"
        class="tool-btn next-slot"
        title="다음 빈칸(□)으로 이동 (Tab)"
        @mousedown.prevent
        @click="onNextSlot"
      >
        다음 빈칸 ▶
      </button>
    </div>

    <p v-if="message" class="toolbar-message" role="alert">{{ message }}</p>
  </div>
</template>

<style scoped>
.math-toolbar {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 8px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-subtle);
}

.group-tabs {
  display: flex;
  gap: 4px;
  overflow-x: auto;
  scrollbar-width: thin;
}

.group-tab {
  flex-shrink: 0;
  min-height: 32px;
  padding: 0 12px;
  border: 1px solid transparent;
  border-radius: 999px;
  background: none;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}

.group-tab.active {
  border-color: var(--color-primary-border);
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.button-row {
  display: flex;
  align-items: flex-start;
  gap: 6px;
}

.buttons {
  display: flex;
  flex: 1;
  flex-wrap: wrap;
  gap: 4px;
  min-width: 0;
}

.math-btn,
.tool-btn {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  min-width: 40px;
  height: 40px;
  padding: 0 8px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  cursor: pointer;
}

.math-btn:hover,
.tool-btn:hover {
  border-color: var(--color-primary-border);
  background: var(--color-primary-soft);
}

.math-btn:focus-visible,
.tool-btn:focus-visible,
.group-tab:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: 1px;
}

.math-btn-face {
  font-size: 14px;
  line-height: 1;
  pointer-events: none;
}

/* 행렬 · 연립방정식처럼 높은 수식도 버튼 안에 들어가게 줄인다. */
.math-btn-face :deep(.katex) {
  font-size: 1em;
}

.tool-btn {
  padding: 0 12px;
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
}

.next-slot {
  color: var(--color-primary);
}

.toolbar-message {
  margin: 0;
  font-size: 13px;
  color: var(--color-danger);
}

/* 모바일: 버튼을 한 줄로 두고 가로로 스크롤한다. "다음 빈칸" 은 오른쪽에 고정 */
@media (max-width: 600px) {
  .buttons {
    flex-wrap: nowrap;
    overflow-x: auto;
    scrollbar-width: thin;
    padding-bottom: 2px;
  }
}
</style>
