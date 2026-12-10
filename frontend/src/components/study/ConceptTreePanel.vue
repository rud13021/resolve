<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import ConceptVideoPanel from '@/components/common/ConceptVideoPanel.vue'
import MathContent from '@/components/common/MathContent.vue'

const props = defineProps({
  nodes: { type: Array, default: () => [] },
  linkToTrail: { type: Boolean, default: true },
})

const viewMode = ref('graph') // 'graph' | 'list'
const selectedId = ref(null)
const hoveredId = ref(null)

// 그래프 패닝 & 줌 상태
const zoom = ref(1)
const pan = ref({ x: 0, y: 0 })
const isPanning = ref(false)
let panStart = { x: 0, y: 0, panX: 0, panY: 0 }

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

const DEPTH_SHORT = {
  0: '핵심 개념',
  1: '직계 선수',
  2: '기초 선수',
  3: '뿌리 개념',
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

const weakCount = computed(
  () => props.nodes.filter((n) => n.masteryStatus === 'WEAK').length,
)

// --- 인터랙티브 지식 그래프 레이아웃 계산 (좌: 뿌리 개념 -> 우: 핵심 개념) ---
const NODE_W = 186
const NODE_H = 84
const COL_GAP = 74
const ROW_GAP = 18
const PAD_X = 24
const PAD_TOP = 54
const PAD_BOTTOM = 24

const graphLayout = computed(() => {
  if (!props.nodes.length) {
    return { width: 520, height: 220, columns: [], nodes: [], edges: [] }
  }

  const descGroups = [...groupedByDepth.value].sort((a, b) => b[0] - a[0])
  const maxRows = Math.max(...descGroups.map(([, list]) => list.length), 1)
  const contentHeight = maxRows * NODE_H + (maxRows - 1) * ROW_GAP
  const width =
    PAD_X * 2 + descGroups.length * NODE_W + Math.max(descGroups.length - 1, 0) * COL_GAP
  const height = PAD_TOP + contentHeight + PAD_BOTTOM

  const positionedNodes = []
  const nodeMap = new Map()
  const columns = []

  descGroups.forEach(([depth, items], colIdx) => {
    const colX = PAD_X + colIdx * (NODE_W + COL_GAP)
    const colHeight = items.length * NODE_H + (items.length - 1) * ROW_GAP
    const startY = PAD_TOP + (contentHeight - colHeight) / 2

    columns.push({
      depth,
      label: DEPTH_SHORT[depth] ?? `Depth ${depth}`,
      x: colX,
      count: items.length,
    })

    items.forEach((node, rowIdx) => {
      const y = startY + rowIdx * (NODE_H + ROW_GAP)
      const placed = {
        ...node,
        colIdx,
        x: colX,
        y,
      }
      positionedNodes.push(placed)
      nodeMap.set(node.conceptId, placed)
    })
  })

  const edges = []
  const edgeKeys = new Set()

  const pushEdge = (fromNode, toNode) => {
    if (!fromNode || !toNode || fromNode.conceptId === toNode.conceptId) return
    const key = `${fromNode.conceptId}->${toNode.conceptId}`
    if (edgeKeys.has(key)) return
    edgeKeys.add(key)

    const x1 = fromNode.x + NODE_W
    const y1 = fromNode.y + NODE_H / 2
    const x2 = toNode.x
    const y2 = toNode.y + NODE_H / 2
    const dx = Math.max(Math.abs(x2 - x1) * 0.5, 34)

    edges.push({
      key,
      fromId: fromNode.conceptId,
      toId: toNode.conceptId,
      isWeakPath: fromNode.masteryStatus === 'WEAK' || toNode.masteryStatus === 'WEAK',
      path: `M ${x1} ${y1} C ${x1 + dx} ${y1}, ${x2 - dx} ${y2}, ${x2} ${y2}`,
    })
  }

  let hasExplicitLinks = false
  for (const node of positionedNodes) {
    const targetId = node.parentConceptId ?? node.parentId ?? node.nextConceptId ?? null
    if (targetId && nodeMap.has(targetId)) {
      const target = nodeMap.get(targetId)
      if (node.x < target.x) {
        pushEdge(node, target)
      } else {
        pushEdge(target, node)
      }
      hasExplicitLinks = true
    }
  }

  if (!hasExplicitLinks) {
    for (let c = 0; c < descGroups.length - 1; c++) {
      const fromList = descGroups[c][1].map((n) => nodeMap.get(n.conceptId))
      const toList = descGroups[c + 1][1].map((n) => nodeMap.get(n.conceptId))

      if (fromList.length * toList.length <= 12) {
        for (const f of fromList) {
          for (const t of toList) pushEdge(f, t)
        }
      } else {
        for (const f of fromList) {
          const sortedTargets = [...toList].sort(
            (a, b) => Math.abs(a.y - f.y) - Math.abs(b.y - f.y),
          )
          pushEdge(f, sortedTargets[0])
          if (sortedTargets[1]) pushEdge(f, sortedTargets[1])
        }
      }
    }
  }

  return { width, height, columns, nodes: positionedNodes, edges }
})

const focusNodeId = computed(() => hoveredId.value ?? selectedNode.value?.conceptId ?? null)

function isEdgeHighlighted(edge) {
  if (!focusNodeId.value) return false
  return edge.fromId === focusNodeId.value || edge.toId === focusNodeId.value
}

function selectNode(conceptId) {
  selectedId.value = conceptId
}

function adjustZoom(delta) {
  zoom.value = Math.min(1.4, Math.max(0.65, Number((zoom.value + delta).toFixed(2))))
}

function resetView() {
  zoom.value = 1
  pan.value = { x: 0, y: 0 }
}

function onStagePointerDown(e) {
  if (e.target.closest('.graph-node')) return
  isPanning.value = true
  panStart = {
    x: e.clientX,
    y: e.clientY,
    panX: pan.value.x,
    panY: pan.value.y,
  }
  window.addEventListener('pointermove', onStagePointerMove)
  window.addEventListener('pointerup', onStagePointerUp)
}

function onStagePointerMove(e) {
  if (!isPanning.value) return
  pan.value = {
    x: panStart.panX + (e.clientX - panStart.x),
    y: panStart.panY + (e.clientY - panStart.y),
  }
}

function onStagePointerUp() {
  isPanning.value = false
  window.removeEventListener('pointermove', onStagePointerMove)
  window.removeEventListener('pointerup', onStagePointerUp)
}

function formatDescription(desc) {
  return (desc || '등록된 개념 설명이 없습니다.').replaceAll('\\n', '\n')
}

watch(
  () => props.nodes,
  () => {
    selectedId.value = null
    resetView()
  },
)

onBeforeUnmount(() => {
  window.removeEventListener('pointermove', onStagePointerMove)
  window.removeEventListener('pointerup', onStagePointerUp)
})
</script>

<template>
  <div class="concept-tree">
    <p v-if="nodes.length === 0" class="empty">연결된 선수 개념 정보가 없습니다.</p>

    <template v-else>
      <div class="tree-topbar">
        <div class="legend">
          <span class="pill status-weak">구멍 주의 (정답률 70% 미만)</span>
          <span class="pill status-mastered">정복 완료 (70% 이상)</span>
          <span class="pill status-untried">미도전</span>
        </div>

        <div class="view-toggle" role="tablist" aria-label="지식 그래프 보기 방식">
          <button type="button" class="toggle-btn" :class="{ active: viewMode === 'graph' }"
            @click="viewMode = 'graph'">
            지식 그래프
          </button>
          <button type="button" class="toggle-btn" :class="{ active: viewMode === 'list' }" @click="viewMode = 'list'">
            단계별 리스트
          </button>
        </div>
      </div>

      <!-- 1. 인터랙티브 지식 그래프 뷰 -->
      <div v-if="viewMode === 'graph'" class="graph-shell">
        <div class="graph-meta">
          <span class="flow-hint">
            기초 선수 개념 → 핵심 개념 흐름 · 노드를 클릭해 상세 설명과 개념 영상을 확인하세요
          </span>

          <div class="meta-right">
            <span v-if="weakCount > 0" class="weak-banner">
              구멍 개념 {{ weakCount }}개 발견
            </span>
            <div class="graph-controls" aria-label="그래프 확대 축소">
              <button type="button" class="ctrl-btn" title="축소" @click="adjustZoom(-0.15)">−</button>
              <span class="zoom-pct">{{ Math.round(zoom * 100) }}%</span>
              <button type="button" class="ctrl-btn" title="확대" @click="adjustZoom(0.15)">+</button>
              <button type="button" class="ctrl-btn ctrl-reset" title="위치 초기화" @click="resetView">
                초기화
              </button>
            </div>
          </div>
        </div>

        <div class="graph-viewport" :class="{ panning: isPanning }" @pointerdown="onStagePointerDown">
          <div class="graph-canvas" :style="{
            width: `${graphLayout.width}px`,
            height: `${graphLayout.height}px`,
            transform: `translate(${pan.x}px, ${pan.y}px) scale(${zoom})`,
          }">
            <!-- 컬럼(Depth) 라벨 -->
            <div v-for="col in graphLayout.columns" :key="`col-${col.depth}`" class="col-header"
              :style="{ left: `${col.x}px`, width: `${NODE_W}px` }">
              <span>{{ col.label }}</span>
              <span class="col-count">{{ col.count }}</span>
            </div>

            <!-- SVG 방향 화살표(엣지) 레이어 -->
            <svg class="graph-edges" :width="graphLayout.width" :height="graphLayout.height" aria-hidden="true">
              <defs>
                <marker id="kg-arrow-default" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="6" markerHeight="6"
                  orient="auto">
                  <path d="M 0 1.5 L 8.5 5 L 0 8.5 z" fill="#cbd5e1" />
                </marker>
                <marker id="kg-arrow-active" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="7" markerHeight="7"
                  orient="auto">
                  <path d="M 0 1.5 L 8.5 5 L 0 8.5 z" fill="#4f46e5" />
                </marker>
                <marker id="kg-arrow-weak" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="7" markerHeight="7"
                  orient="auto">
                  <path d="M 0 1.5 L 8.5 5 L 0 8.5 z" fill="#e03131" />
                </marker>
              </defs>

              <path v-for="edge in graphLayout.edges" :key="edge.key" :d="edge.path" fill="none" :stroke="isEdgeHighlighted(edge)
                  ? edge.isWeakPath
                    ? '#e03131'
                    : '#4f46e5'
                  : edge.isWeakPath
                    ? '#fca5a5'
                    : '#cbd5e1'
                " :stroke-width="isEdgeHighlighted(edge) ? 2.6 : 1.6"
                :stroke-dasharray="edge.isWeakPath && !isEdgeHighlighted(edge) ? '5 4' : 'none'" :marker-end="isEdgeHighlighted(edge)
                    ? edge.isWeakPath
                      ? 'url(#kg-arrow-weak)'
                      : 'url(#kg-arrow-active)'
                    : 'url(#kg-arrow-default)'
                  " class="edge-path" />
            </svg>

            <!-- 인터랙티브 개념 노드 카드 레이어 -->
            <button v-for="node in graphLayout.nodes" :key="node.conceptId" type="button" class="graph-node" :class="[
              STATUS_META[node.masteryStatus]?.className || 'status-untried',
              {
                active: selectedNode?.conceptId === node.conceptId,
                'is-root-target': node.depth === 0,
              },
            ]" :style="{
                left: `${node.x}px`,
                top: `${node.y}px`,
                width: `${NODE_W}px`,
                height: `${NODE_H}px`,
              }" @click="selectNode(node.conceptId)" @mouseenter="hoveredId = node.conceptId"
              @mouseleave="hoveredId = null">
              <div class="gnode-top">
                <span class="gnode-sem">{{ node.semester || '개념' }}</span>
                <span v-if="node.masteryStatus === 'WEAK'" class="gnode-dot weak-pulse" title="구멍 주의" />
                <span v-else-if="node.solvedCount > 0" class="gnode-stat">
                  {{ node.correctCount }}/{{ node.solvedCount }}
                </span>
              </div>
              <div class="gnode-name">
                <MathContent :content="node.name" inline />
              </div>
            </button>
          </div>
        </div>
      </div>

      <!-- 2. 기존 단계별 리스트 뷰 -->
      <div v-else class="depth-list">
        <div v-for="[depth, items] in groupedByDepth" :key="depth" class="depth-row">
          <div class="depth-label">{{ DEPTH_LABEL[depth] ?? `Depth ${depth}` }}</div>
          <div class="node-chips">
            <button v-for="node in items" :key="node.conceptId" type="button" class="node-chip" :class="[
              STATUS_META[node.masteryStatus]?.className || 'status-untried',
              { active: selectedNode?.conceptId === node.conceptId },
            ]" @click="selectNode(node.conceptId)">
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

      <!-- 3. 선택된 개념 상세 설명 + 개념 영상 학습 -->
      <div v-if="selectedNode" class="node-detail">
        <div class="detail-head">
          <div>
            <div class="detail-badges">
              <span class="semester-tag">{{ selectedNode.semester }}</span>
              <span class="pill" :class="STATUS_META[selectedNode.masteryStatus]?.className || 'status-untried'">
                {{ STATUS_META[selectedNode.masteryStatus]?.label || '미도전' }}
              </span>
            </div>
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

        <ConceptVideoPanel :concept="selectedNode" />
      </div>
    </template>
  </div>
</template>

<style scoped>
.concept-tree {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.empty {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
}

.tree-topbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.pill {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 700;
}

.view-toggle {
  display: inline-flex;
  padding: 3px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: var(--color-bg);
}

.toggle-btn {
  border: none;
  background: transparent;
  padding: 5px 12px;
  border-radius: 7px;
  font: inherit;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--color-text-sub);
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.toggle-btn.active {
  background: var(--color-primary);
  color: #ffffff;
}

/* --- 인터랙티브 지식 그래프 --- */
.graph-shell {
  border: 1px solid var(--color-border);
  border-radius: var(--radius, 14px);
  background: var(--color-bg);
  overflow: hidden;
}

.graph-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding: 9px 14px;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface);
  font-size: 12px;
}

.flow-hint {
  color: var(--color-text-sub);
}

.meta-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.weak-banner {
  padding: 3px 9px;
  border-radius: 999px;
  background: #fff5f5;
  border: 1px solid #ffc9c9;
  color: #c92a2a;
  font-weight: 700;
  font-size: 11.5px;
}

.graph-controls {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 4px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: var(--color-bg);
}

.ctrl-btn {
  min-width: 24px;
  height: 24px;
  padding: 0 6px;
  border: 1px solid var(--color-border);
  border-radius: 5px;
  background: #ffffff;
  color: var(--color-text);
  font: inherit;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}

.ctrl-btn:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.ctrl-reset {
  font-size: 11px;
}

.zoom-pct {
  min-width: 38px;
  text-align: center;
  font-size: 11px;
  font-weight: 700;
  color: var(--color-text-sub);
  font-variant-numeric: tabular-nums;
}

.graph-viewport {
  position: relative;
  overflow: auto;
  min-height: 240px;
  max-height: 440px;
  cursor: grab;
  background-image: radial-gradient(rgba(148, 163, 184, 0.28) 1px, transparent 1px);
  background-size: 18px 18px;
  user-select: none;
}

.graph-viewport.panning {
  cursor: grabbing;
}

.graph-canvas {
  position: relative;
  transform-origin: top left;
  transition: transform 0.08s ease-out;
}

.col-header {
  position: absolute;
  top: 14px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 4px 10px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid var(--color-border);
  font-size: 11.5px;
  font-weight: 800;
  color: var(--color-text-sub);
}

.col-count {
  padding: 1px 6px;
  border-radius: 999px;
  background: var(--color-bg);
  font-size: 11px;
}

.graph-edges {
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.edge-path {
  transition: stroke 0.16s ease, stroke-width 0.16s ease;
}

.graph-node {
  position: absolute;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  align-items: flex-start;
  padding: 10px 12px;
  border: 1.5px solid transparent;
  border-radius: 12px;
  text-align: left;
  font: inherit;
  cursor: pointer;
  box-shadow: 0 3px 10px rgba(15, 23, 42, 0.06);
  transition:
    transform 0.14s ease,
    box-shadow 0.14s ease,
    border-color 0.14s ease;
}

.graph-node:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 18px rgba(15, 23, 42, 0.12);
  z-index: 3;
}

.graph-node.active {
  box-shadow: 0 0 0 2.5px var(--color-primary), 0 8px 20px rgba(79, 70, 229, 0.18);
  z-index: 4;
}

.graph-node.is-root-target {
  border-width: 2px;
}

.gnode-top {
  width: 100%;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 6px;
}

.gnode-sem {
  font-size: 10.5px;
  font-weight: 700;
  opacity: 0.85;
}

.gnode-stat {
  padding: 1px 6px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.08);
  font-size: 10.5px;
  font-weight: 700;
}

.gnode-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: #e03131;
}

.weak-pulse {
  box-shadow: 0 0 0 0 rgba(224, 49, 49, 0.55);
  animation: pulse-weak 1.8s infinite;
}

@keyframes pulse-weak {
  0% {
    box-shadow: 0 0 0 0 rgba(224, 49, 49, 0.55);
  }

  70% {
    box-shadow: 0 0 0 7px rgba(224, 49, 49, 0);
  }

  100% {
    box-shadow: 0 0 0 0 rgba(224, 49, 49, 0);
  }
}

.gnode-name {
  width: 100%;
  font-size: 12.5px;
  font-weight: 700;
  line-height: 1.35;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* --- 리스트 뷰 --- */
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

/* --- 하단 개념 상세 --- */
.node-detail {
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.detail-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  flex-wrap: wrap;
}

.detail-badges {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  margin-bottom: 5px;
}

.semester-tag {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 999px;
  background: #e7f5ff;
  color: #1971c2;
  font-size: 11.5px;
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
