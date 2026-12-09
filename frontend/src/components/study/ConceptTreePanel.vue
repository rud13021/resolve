<script setup>
import { computed, ref } from 'vue'
import { RouterLink } from 'vue-router'
import MathContent from '@/components/common/MathContent.vue'

const props = defineProps({
  nodes: { type: Array, default: () => [] },
  linkToTrail: { type: Boolean, default: true },
})

const selectedId = ref(null)

const STATUS_META = {
  MASTERED: { label: '정복 완료', className: 'status-mastered' },
  WEAK: { label: '구멍 주의', className: 'status-weak' },
  UNTRIED: { label: '미도전', className: 'status-untried' },
}

const DEPTH_LABEL = {
  0: '핵심 개념 (현재 문제)',
  1: '직계 선수 개념 (1단계 아래)',
  2: '기초 선수 개념 (2단계 아래)',
  3: '뿌리 개념 (3단계 아래)',
}

const groupedByDepth = computed(() => {
  const map = new Map()
  for (const node of props.nodes) {
    const d = node.depth ?? 0
    if (!map.has(d)) map.set(d, [])
    map.get(d).push(node)
  }
  return [...map.entries()].sort((a, b) => a[0] - b[0])
})

const selectedNode = computed(() => {
  if (!props.nodes.length) return null
  return props.nodes.find((n) => n.conceptId === selectedId.value) ?? props.nodes[0]
})

function formatDescription(desc) {
  return (desc || '등록된 개념 설명이 없습니다.').replaceAll('\\n', '\n')
}
</script>

<template>
  <div class="concept-tree">
    <p v-if="nodes.length === 0" class="empty">연결된 선수 개념 정보가 없습니다.</p>

    <template v-else>
      <div class="legend">
        <span class="pill status-weak">구멍 주의 (정답률 70% 미만)</span>
        <span class="pill status-mastered">정복 완료 (70% 이상)</span>
        <span class="pill status-untried">미도전</span>
      </div>

      <div class="depth-list">
        <div v-for="[depth, items] in groupedByDepth" :key="depth" class="depth-row">
          <div class="depth-label">{{ DEPTH_LABEL[depth] ?? `Depth ${depth}` }}</div>
          <div class="node-chips">
            <button v-for="node in items" :key="node.conceptId" type="button" class="node-chip" :class="[
              STATUS_META[node.masteryStatus]?.className || 'status-untried',
              { active: selectedNode?.conceptId === node.conceptId },
            ]" @click="selectedId = node.conceptId">
              <span class="chip-name">
                <MathContent :content="node.name" inline />
              </span>
              <span class="chip-semester">{{ node.semester }}</span>
              <span v-if="node.solvedCount > 0" class="chip-stat">
                {{ node.correctCount }}/{{ node.solvedCount }}
              </span>
            </button>
          </div>
        </div>
      </div>

      <div v-if="selectedNode" class="node-detail">
        <div class="detail-head">
          <div>
            <span class="semester-tag">{{ selectedNode.semester }}</span>
            <h4 class="detail-title">
              <MathContent :content="selectedNode.name" inline />
            </h4>
            <p v-if="selectedNode.chapter" class="detail-chapter">{{ selectedNode.chapter }}</p>
          </div>
          <RouterLink v-if="linkToTrail" :to="{ name: 'trail-node', params: { conceptId: selectedNode.conceptId } }"
            class="btn btn-secondary btn-sm">
            이 개념 문제 풀기
          </RouterLink>
        </div>
        <MathContent :content="formatDescription(selectedNode.description)" class="detail-desc" />
      </div>
    </template>
  </div>
</template>

<style scoped>
.concept-tree {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.empty {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
}

.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.pill {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
}

.depth-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.depth-row {
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-bg);
}

.depth-label {
  margin-bottom: 8px;
  font-size: 12px;
  font-weight: 700;
  color: var(--color-text-sub);
}

.node-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.node-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border: 1.5px solid transparent;
  border-radius: 999px;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
  transition: transform 0.12s ease, box-shadow 0.12s ease;
}

.node-chip:hover {
  transform: translateY(-1px);
}

.node-chip.active {
  box-shadow: 0 0 0 2px var(--color-primary);
}

.chip-name {
  font-weight: 600;
}

.chip-semester {
  font-size: 11px;
  opacity: 0.8;
}

.chip-stat {
  padding: 1px 6px;
  border-radius: 999px;
  background: rgba(0, 0, 0, 0.08);
  font-size: 11px;
  font-weight: 700;
}

.status-weak {
  background: #fff5f5;
  color: #c92a2a;
  border-color: #ffc9c9;
}

.status-mastered {
  background: #ebfbee;
  color: #2b8a3e;
  border-color: #b2f2bb;
}

.status-untried {
  background: var(--color-surface);
  color: var(--color-text);
  border-color: var(--color-border);
}

.node-detail {
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.detail-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.semester-tag {
  display: inline-block;
  margin-bottom: 4px;
  padding: 2px 8px;
  border-radius: 999px;
  background: #e7f5ff;
  color: #1971c2;
  font-size: 12px;
  font-weight: 700;
}

.detail-title {
  margin: 0;
  font-size: 16px;
}

.detail-chapter {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--color-text-sub);
}

.detail-desc {
  font-size: 14px;
  color: var(--color-text);
  overflow-x: auto;
}

.btn-sm {
  height: 34px;
  padding: 0 12px;
  font-size: 13px;
  white-space: nowrap;
}

@media (max-width: 640px) {
  .detail-head .btn-sm {
    width: 100%;
  }
}
</style>
