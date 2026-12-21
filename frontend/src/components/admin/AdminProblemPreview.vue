<script setup>
import { computed } from 'vue'
import MathContent from '@/components/common/MathContent.vue'
import { parseChoices } from '@/utils/problemChoices'

/**
 * 문제 미리보기: 본문 · 보기 · 정답 · 해설을 사용자 문제 풀이 화면과 같은 방식(MathContent)으로 그린다.
 * 상세 패널과 수정 화면의 실시간 미리보기가 함께 쓴다.
 */
const props = defineProps({
  questionText: { type: String, default: '' },
  choices: { type: String, default: null },
  answer: { type: String, default: '' },
  solution: { type: String, default: null },
})

const parsed = computed(() => parseChoices(props.choices))
</script>

<template>
  <div class="problem-preview">
    <section class="block">
      <h4 class="block-title">문제</h4>
      <div class="question">
        <MathContent :content="questionText" mode="html" />
      </div>
    </section>

    <section v-if="choices" class="block">
      <h4 class="block-title">보기</h4>
      <ol v-if="parsed.length > 0" class="choices">
        <li
          v-for="choice in parsed"
          :key="choice.symbol"
          class="choice"
          :class="{ correct: choice.symbol === answer }"
        >
          <span class="symbol">{{ choice.symbol }}</span>
          <MathContent :content="choice.text" />
        </li>
      </ol>
      <template v-else>
        <p class="warn">보기를 ①~⑤ 로 나누지 못해 원문 그대로 보여요.</p>
        <MathContent :content="choices" class="raw" />
      </template>
    </section>

    <section class="block">
      <h4 class="block-title">정답</h4>
      <p class="answer"><MathContent :content="answer" inline /></p>
    </section>

    <section class="block">
      <h4 class="block-title">해설</h4>
      <div v-if="solution" class="solution">
        <MathContent :content="solution" mode="html" />
      </div>
      <p v-else class="empty">해설이 없어요.</p>
    </section>
  </div>
</template>

<style scoped>
.problem-preview {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.block-title {
  margin: 0 0 6px;
  color: var(--color-text-sub);
  font-size: 13px;
}

.question,
.solution {
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-subtle);
  overflow-wrap: anywhere;
  overflow-x: auto;
}

.choices {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.choice {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 8px 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.choice.correct {
  border-color: var(--color-success);
  background: var(--color-success-bg);
}

.symbol {
  font-weight: 700;
}

.warn {
  margin: 0 0 6px;
  color: var(--color-warn);
  font-size: 13px;
}

.raw {
  overflow-wrap: anywhere;
}

.answer {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}

.empty {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 13.5px;
}
</style>
