<script setup>
import { onMounted, ref } from 'vue'
import { getAdminSystemHealth } from '@/api/admin'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/**
 * 대시보드 하단 시스템 상태 (F1336): Spring Boot 서버 · DB 연결 · AI 서버(FastAPI /health).
 * 자동으로 다시 확인하지 않는다. "다시 확인"을 누를 때만 부른다. (AI 서버 확인은 최대 2초)
 */
const NAMES = { SERVER: 'API 서버', DATABASE: '데이터베이스', AI_SERVER: 'AI 서버' }

const health = ref(null)
const loading = ref(false)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getAdminSystemHealth()
    health.value = data
  } catch (error) {
    health.value = null
    errorMessage.value = getAdminErrorMessage(error, 'API 서버에 연결하지 못했어요.')
  } finally {
    loading.value = false
  }
}
onMounted(load)

function uptimeText(seconds) {
  const days = Math.floor(seconds / 86400)
  const hours = Math.floor((seconds % 86400) / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  if (days) return `${days}일 ${hours}시간`
  if (hours) return `${hours}시간 ${minutes}분`
  return minutes ? `${minutes}분` : '1분 미만'
}

function detailText(component) {
  if (component.name === 'SERVER' && health.value)
    return `${component.version} · ${uptimeText(health.value.uptimeSeconds)} 동안 실행 중`
  const parts = []
  if (component.latencyMs !== null && component.latencyMs !== undefined)
    parts.push(`${component.latencyMs.toLocaleString()}ms`)
  if (component.version) parts.push(`v${component.version}`)
  if (component.message) parts.push(component.message)
  return parts.join(' · ')
}
</script>

<template>
  <section class="card health-card" aria-labelledby="health-title">
    <div class="head">
      <h2 id="health-title" class="title">시스템 상태</h2>
      <span v-if="health" class="checked">{{ formatDateTime(health.checkedAt) }} 확인</span>
      <button type="button" class="btn-link" :disabled="loading" @click="load">
        {{ loading ? '확인 중…' : '다시 확인' }}
      </button>
    </div>

    <ul v-if="health" class="components" :class="{ dimmed: loading }">
      <li v-for="component in health.components" :key="component.name" class="component">
        <AdminStatusBadge
          :label="component.status === 'UP' ? '정상' : '응답 없음'"
          :tone="component.status === 'UP' ? 'success' : 'danger'"
        />
        <span class="name">{{ NAMES[component.name] ?? component.name }}</span>
        <span class="detail">{{ detailText(component) }}</span>
      </li>
    </ul>
    <ul v-else-if="errorMessage" class="components">
      <li class="component">
        <AdminStatusBadge label="응답 없음" tone="danger" />
        <span class="name">API 서버</span>
        <span class="detail">{{ errorMessage }}</span>
      </li>
    </ul>
    <p v-else class="checked">확인 중…</p>
  </section>
</template>

<style scoped>
.head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 12px;
}

.title {
  margin: 0;
  font-size: 16px;
}

.checked {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.head .btn-link {
  margin-left: auto;
}

.components {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.component {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
  gap: 4px 10px;
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.name {
  font-weight: 600;
  font-size: 14px;
}

.detail {
  grid-column: 1 / -1;
  color: var(--color-text-sub);
  font-size: 13px;
  overflow-wrap: break-word;
}

.dimmed {
  opacity: 0.5;
}

@media (max-width: 900px) {
  .components {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
