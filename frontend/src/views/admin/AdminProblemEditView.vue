<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { getAdminProblem, updateAdminProblem } from '@/api/admin'
import AdminConfirmModal from '@/components/admin/AdminConfirmModal.vue'
import AdminProblemPreview from '@/components/admin/AdminProblemPreview.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import { useToastStore } from '@/stores/toast'
import { getAdminErrorMessage, getErrorField } from '@/utils/error'

/**
 * 문제 내용 수정 (F1320): 왼쪽에서 원문(LaTeX · HTML)을 고치면 오른쪽에 사용자 화면과 같은 방식으로 바로 그린다.
 * 바꿀 수 있는 칸은 본문 · 보기 · 정답 · 해설뿐이고, 저장할 때는 바뀐 칸만 보낸다. 저장 전에 확인 모달을 띄운다.
 */
const FIELDS = [
  { key: 'questionText', label: '문제 본문', max: 30000, rows: 10 },
  { key: 'choices', label: '보기', max: 2000, rows: 4 },
  { key: 'answer', label: '정답', max: 255, rows: 1 },
  { key: 'solution', label: '해설', max: 20000, rows: 8 },
]
const CHOICE_ANSWERS = ['①', '②', '③', '④', '⑤']

const route = useRoute()
const router = useRouter()
const toast = useToastStore()

const problemId = computed(() => Number(route.params.problemId))
const original = ref(null)
const form = ref({ questionText: '', choices: '', answer: '', solution: '' })
const loading = ref(true)
const loadError = ref('')
const saving = ref(false)
const saved = ref(false)
const serverErrors = ref({})

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const { data } = await getAdminProblem(problemId.value)
    original.value = data
    form.value = {
      questionText: data.questionText ?? '',
      choices: data.choices ?? '',
      answer: data.answer ?? '',
      solution: data.solution ?? '',
    }
  } catch (error) {
    original.value = null
    loadError.value = getAdminErrorMessage(error, '문제를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(problemId, load, { immediate: true })

const isChoiceType = computed(() => original.value?.problemType === '객관식')
// 주관식은 보기 칸이 비어 있으므로 숨긴다. (서버도 주관식 보기는 받지 않는다)
const visibleFields = computed(() =>
  FIELDS.filter((field) => field.key !== 'choices' || isChoiceType.value),
)

const originalValue = (key) => original.value?.[key] ?? ''
const changedKeys = computed(() =>
  original.value
    ? visibleFields.value.map((f) => f.key).filter((key) => form.value[key] !== originalValue(key))
    : [],
)
const dirty = computed(() => changedKeys.value.length > 0 && !saved.value)

const errors = computed(() => {
  const result = {}
  for (const field of visibleFields.value) {
    const value = form.value[field.key]
    if (value.length > field.max)
      result[field.key] = `${field.max.toLocaleString()}자 이하로 입력해 주세요.`
  }
  if (!form.value.questionText.trim()) result.questionText = '문제 본문을 입력해 주세요.'
  if (!form.value.answer.trim()) result.answer = '정답을 입력해 주세요.'
  else if (isChoiceType.value && !CHOICE_ANSWERS.includes(form.value.answer.trim()))
    result.answer = '객관식 정답은 ①~⑤ 중 하나로 입력해 주세요.'
  if (isChoiceType.value && !form.value.choices.trim())
    result.choices = '객관식 문제는 보기를 비울 수 없어요.'
  return { ...result, ...serverErrors.value }
})
const hasErrors = computed(() => Object.keys(errors.value).length > 0)

watch(
  form,
  () => {
    serverErrors.value = {}
  },
  { deep: true },
)

const labelOfField = (key) => FIELDS.find((f) => f.key === key)?.label ?? key

const confirmOpen = ref(false)

function askSave() {
  if (!changedKeys.value.length || hasErrors.value) return
  confirmOpen.value = true
}

async function save() {
  saving.value = true
  try {
    const changes = Object.fromEntries(changedKeys.value.map((key) => [key, form.value[key]]))
    await updateAdminProblem(problemId.value, changes)
    saved.value = true
    confirmOpen.value = false
    toast.success('문제를 수정했어요.')
    router.push({ name: 'admin-problems', query: { detail: problemId.value } })
  } catch (error) {
    confirmOpen.value = false
    const field = getErrorField(error)
    const message = getAdminErrorMessage(error, '문제를 수정하지 못했어요.')
    if (field && FIELDS.some((f) => f.key === field)) serverErrors.value = { [field]: message }
    else toast.error(message)
  } finally {
    saving.value = false
  }
}

function resetField(key) {
  form.value[key] = originalValue(key)
}

onBeforeRouteLeave(() => {
  if (dirty.value && !window.confirm('저장하지 않은 수정 내용이 있어요. 나갈까요?')) return false
  return true
})
</script>

<template>
  <section class="edit-page">
    <div class="page-head">
      <RouterLink
        :to="{ name: 'admin-problems', query: { detail: problemId } }"
        class="text-link back"
      >
        ← 문제 관리로
      </RouterLink>
    </div>

    <div v-if="loading" class="state">불러오는 중…</div>
    <div v-else-if="loadError" class="state">
      <p>{{ loadError }}</p>
      <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
    </div>

    <template v-else-if="original">
      <header class="problem-head">
        <h2 class="title">#{{ original.problemId }} · {{ original.problemCode }}</h2>
        <AdminStatusBadge
          :label="original.active ? '활성' : '비활성'"
          :tone="original.active ? 'success' : 'muted'"
        />
        <AdminStatusBadge :label="original.problemType" tone="primary" />
        <span class="meta">
          {{ original.school }} {{ original.grade }} · {{ original.category }} · 난이도
          {{ original.difficulty }}
        </span>
      </header>
      <p class="alert alert-info notice">
        정답을 바꿔도 이미 채점된 풀이 기록은 다시 채점하지 않아요. 본문 · 해설은 문제 풀이 화면과
        같은 방식(LaTeX · HTML)으로 그려져요.
      </p>

      <div class="editor">
        <form class="fields" @submit.prevent="askSave">
          <div v-for="field in visibleFields" :key="field.key" class="field">
            <div class="field-head">
              <label :for="`field-${field.key}`" class="label">{{ field.label }}</label>
              <span v-if="changedKeys.includes(field.key)" class="changed">
                수정됨
                <button type="button" class="btn-link" @click="resetField(field.key)">
                  되돌리기
                </button>
              </span>
            </div>
            <input
              v-if="field.rows === 1"
              :id="`field-${field.key}`"
              v-model="form[field.key]"
              class="input mono"
              :class="{ invalid: errors[field.key] }"
              :aria-invalid="!!errors[field.key]"
              :aria-describedby="errors[field.key] ? `field-${field.key}-error` : undefined"
              :placeholder="isChoiceType ? '① ~ ⑤' : '예: 12, 3/4, x=2'"
            />
            <textarea
              v-else
              :id="`field-${field.key}`"
              v-model="form[field.key]"
              class="input mono"
              :class="{ invalid: errors[field.key] }"
              :rows="field.rows"
              :aria-invalid="!!errors[field.key]"
              :aria-describedby="errors[field.key] ? `field-${field.key}-error` : undefined"
              spellcheck="false"
            />
            <span class="field-foot">
              <span v-if="errors[field.key]" :id="`field-${field.key}-error`" class="error">
                {{ errors[field.key] }}
              </span>
              <span v-else-if="field.key === 'solution'" class="hint">비우면 해설을 지워요.</span>
              <span class="count">
                {{ form[field.key].length.toLocaleString() }} / {{ field.max.toLocaleString() }}
              </span>
            </span>
          </div>

          <div class="actions">
            <RouterLink
              :to="{ name: 'admin-problems', query: { detail: problemId } }"
              class="btn btn-secondary"
            >
              취소
            </RouterLink>
            <button
              type="submit"
              class="btn btn-primary"
              :disabled="!changedKeys.length || hasErrors || saving"
            >
              {{ changedKeys.length ? `저장 (${changedKeys.length}칸)` : '저장' }}
            </button>
          </div>
        </form>

        <aside class="preview-pane" aria-label="미리보기">
          <h3 class="preview-title">미리보기</h3>
          <AdminProblemPreview
            :question-text="form.questionText"
            :choices="isChoiceType ? form.choices : null"
            :answer="form.answer.trim()"
            :solution="form.solution.trim() ? form.solution : null"
          />
        </aside>
      </div>
    </template>

    <AdminConfirmModal
      v-model:open="confirmOpen"
      title="문제 수정"
      confirm-label="저장"
      :busy="saving"
      @confirm="save"
    >
      <p class="confirm-text">
        <strong>#{{ original?.problemId }}</strong> 문제의
        <strong>{{ changedKeys.map(labelOfField).join(' · ') }}</strong
        >을(를) 바꿔요. 저장하면 사용자 화면에 바로 반영돼요.
      </p>
      <p v-if="changedKeys.includes('answer')" class="confirm-warn">
        정답: {{ original?.answer }} → {{ form.answer.trim() }}
      </p>
    </AdminConfirmModal>
  </section>
</template>

<style scoped>
.edit-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-width: 1400px;
}

.back {
  font-size: 14px;
}

.state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 60px 0;
  color: var(--color-text-sub);
}

.problem-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.title {
  margin: 0 4px 0 0;
  font-size: 19px;
  overflow-wrap: anywhere;
}

.meta {
  color: var(--color-text-sub);
  font-size: 13.5px;
}

.notice {
  margin: 0;
  font-size: 13px;
}

.editor {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}

@media (width < 1100px) {
  .editor {
    grid-template-columns: minmax(0, 1fr);
  }
}

.fields {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.label {
  font-size: 14px;
  font-weight: 600;
}

.changed {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--color-primary);
  font-size: 12.5px;
  font-weight: 600;
}

.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 13px;
  line-height: 1.55;
}

textarea.mono {
  resize: vertical;
}

.field-foot {
  display: flex;
  gap: 8px;
  font-size: 12.5px;
}

.error {
  color: var(--color-danger);
}

.hint {
  color: var(--color-text-muted);
}

.count {
  margin-left: auto;
  color: var(--color-text-muted);
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.preview-pane {
  position: sticky;
  top: 76px;
  max-height: calc(100vh - 96px);
  overflow-y: auto;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.preview-title {
  margin: 0 0 12px;
  font-size: 15px;
}

.confirm-text {
  margin: 0;
}

.confirm-warn {
  margin: 10px 0 0;
  color: var(--color-warn);
  font-weight: 600;
}
</style>
