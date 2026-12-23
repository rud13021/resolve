<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getCoachingLogs, requestAiTutor, requestVisionGrade } from '@/api/ai'
import { getProblem, getProblemConcepts, getProblemRecommend } from '@/api/problem'
import { submitProblem } from '@/api/study'
import MathContent from '@/components/common/MathContent.vue'
import ProblemReportModal from '@/components/report/ProblemReportModal.vue'
import ConceptTreePanel from '@/components/study/ConceptTreePanel.vue'
import HandwritingPad from '@/components/study/HandwritingPad.vue'
import MarkdownMath from '@/components/study/MarkdownMath.vue'
import { useAuthStore } from '@/stores/auth'
import { useMembershipStore } from '@/stores/membership'
import { notifyChallengeUpdates } from '@/utils/challenge'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'
import { useToastStore } from '@/stores/toast'

const route = useRoute()
const auth = useAuthStore()
// 문제 오류 신고 모달 (F1325)
const problemReportOpen = ref(false)
const membership = useMembershipStore()
const toast = useToastStore()

const problemId = computed(() => Number(route.params.problemId))
const clinicCardRef = ref(null)

// 문제 & 선수 개념 & 추천 상태
const problem = ref(null)
const concepts = ref([])
const recommend = ref({ twinProblems: [], steppingStoneProblems: [] })
const loading = ref(true)
const errorMessage = ref('')

// 풀이 타이머 & 채점 상태
const elapsedSeconds = ref(0)
let timerId = null
const submittedAnswer = ref('')
const addToWrongNote = ref(true)
const submitting = ref(false)
const submitResult = ref(null)
const submitError = ref('')

// 하단 3탭 상태 ('concepts' | 'tutor' | 'vision')
const activeTab = ref('concepts')

// AI RAG 튜터 상태 & 단계 안내
const TUTOR_STAGES = [
  '지식 그래프에서 선수 개념 트리를 역추적하고 있어요…',
  '교육과정 개념 설명과 오답 원인을 분석하고 있어요…',
  '눈높이에 맞춘 단계별 풀이와 학습 팁을 작성하고 있어요…',
]
const tutorQuestion = ref('')
const tutorLoading = ref(false)
const tutorStageIdx = ref(0)
let tutorStageTimer = null
const tutorResult = ref(null)
const tutorError = ref('')

// 손글씨 Vision 채점 상태 (웹 연습장 + 사진 업로드 2모드)
const VISION_STAGES = [
  '손글씨 이미지를 정방향 보정하고 전송하고 있어요…',
  '풀이 노트의 수식을 OCR로 줄 단위 인식하고 있어요…',
  '단계별 논리 검산과 부분점수를 채점하고 있어요…',
]
const visionInputMode = ref('pad') // 'pad' | 'upload'
const handwritingPadRef = ref(null)
const padHasContent = ref(false)
const visionFile = ref(null)
const visionPreviewUrl = ref('')
const visionRotation = ref(0)
const visionAnswer = ref('')
const visionLoading = ref(false)
const visionStageIdx = ref(0)
let visionStageTimer = null
const visionResult = ref(null)
const visionError = ref('')
const visionCameraInputRef = ref(null)
const visionAlbumInputRef = ref(null)

// 이 문제의 과거 AI 이력
const coachingHistory = ref([])

const canSubmitVision = computed(() => {
  if (visionLoading.value) return false
  return visionInputMode.value === 'pad' ? padHasContent.value : Boolean(visionFile.value)
})

const parsedChoices = computed(() => {
  const raw = problem.value?.choices
  if (!raw) return []
  const matches = [...raw.matchAll(/([①②③④⑤])\s*([\s\S]*?)(?=(?:\s*\/\s*)?[①②③④⑤]|$)/g)]
  if (matches.length >= 2) {
    const seen = new Set()
    return matches
      .map((m) => ({ symbol: m[1], text: m[2].replace(/\s*\/\s*$/, '').trim() }))
      .filter((c) => {
        if (seen.has(c.symbol)) return false
        seen.add(c.symbol)
        return true
      })
  }
  return []
})

const formattedTimer = computed(() => {
  const min = String(Math.floor(elapsedSeconds.value / 60)).padStart(2, '0')
  const sec = String(elapsedSeconds.value % 60).padStart(2, '0')
  return `${min}:${sec}`
})

function startTimer() {
  stopTimer()
  elapsedSeconds.value = 0
  timerId = window.setInterval(() => {
    elapsedSeconds.value += 1
  }, 1000)
}

function stopTimer() {
  if (timerId !== null) {
    window.clearInterval(timerId)
    timerId = null
  }
}

function stopStageTimers() {
  if (tutorStageTimer !== null) {
    window.clearInterval(tutorStageTimer)
    tutorStageTimer = null
  }
  if (visionStageTimer !== null) {
    window.clearInterval(visionStageTimer)
    visionStageTimer = null
  }
}

function openClinicTab(tab, visionMode = null) {
  activeTab.value = tab
  if (tab === 'vision' && visionMode) {
    visionInputMode.value = visionMode
  }
  clinicCardRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

const VALID_CLINIC_TABS = new Set(['concepts', 'tutor', 'vision'])

function applyRouteTabQuery({ scroll = false } = {}) {
  const tab = String(route.query.tab || '')
  if (!VALID_CLINIC_TABS.has(tab)) return
  activeTab.value = tab
  if (tab === 'vision' && (route.query.mode === 'pad' || route.query.mode === 'upload')) {
    visionInputMode.value = route.query.mode
  }
  if (scroll) {
    nextTick(() => {
      clinicCardRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    })
  }
}

// 문제가 바뀔 때마다 1씩 늘린다. 요청을 보낼 때의 값과 다르면 늦게 온 응답이다.
let problemSeq = 0

function resetLocalState() {
  problemSeq += 1
  submitting.value = false
  tutorLoading.value = false
  visionLoading.value = false
  stopStageTimers()
  activeTab.value = 'concepts'
  submittedAnswer.value = ''
  submitResult.value = null
  submitError.value = ''
  tutorQuestion.value = ''
  tutorResult.value = null
  tutorError.value = ''
  clearVisionFile()
  handwritingPadRef.value?.clearCanvas()
  padHasContent.value = false
  visionAnswer.value = ''
  visionResult.value = null
  visionError.value = ''
  coachingHistory.value = []
}

function isQuotaExceededError(error) {
  const status = error?.response?.status
  const code = error?.response?.data?.data?.code || error?.response?.data?.code || error?.code
  return status === 402 || code === 'AI_QUOTA_EXCEEDED'
}

async function loadProblemData() {
  loading.value = true
  errorMessage.value = ''
  resetLocalState()
  const seq = problemSeq // resetLocalState() 가 값을 늘린 뒤에 잡는다
  try {
    const [probRes, conceptRes, recRes] = await Promise.all([
      getProblem(problemId.value, false),
      getProblemConcepts(problemId.value),
      getProblemRecommend(problemId.value),
    ])
    if (seq !== problemSeq) return
    problem.value = probRes.data
    concepts.value = conceptRes.data ?? []
    recommend.value = recRes.data ?? { twinProblems: [], steppingStoneProblems: [] }
    startTimer()

    if (auth.isLoggedIn) {
      loadHistory()
    }
  } catch (error) {
    if (seq !== problemSeq) return
    errorMessage.value = getErrorMessage(error, '문제를 불러오지 못했어요.')
  } finally {
    if (seq === problemSeq) {
      loading.value = false
      if (problem.value) {
        applyRouteTabQuery({ scroll: true })
      }
    }
  }
}

async function loadHistory() {
  const seq = problemSeq
  try {
    const { data } = await getCoachingLogs({ problemId: problemId.value, page: 0, size: 10 })
    if (seq !== problemSeq) return
    coachingHistory.value = data.content ?? []
  } catch {
    // 이력 조회 실패는 화면 흐름을 막지 않음
  }
}

async function handleSubmit() {
  submitError.value = ''
  const answer = submittedAnswer.value.trim()
  if (!answer) {
    submitError.value = '답안을 선택하거나 입력해 주세요.'
    return
  }

  const seq = problemSeq
  const targetProblemId = problemId.value
  submitting.value = true
  try {
    const { data } = await submitProblem({
      problemId: targetProblemId,
      submittedAnswer: answer,
      solvedSeconds: elapsedSeconds.value,
      addToWrongNote: addToWrongNote.value,
    })
    notifyChallengeUpdates(data.challengeUpdates)

    const hasChallengeMilestone = (data?.challengeUpdates ?? []).some(
      (u) => u.newlyCompleted || u.newTier === 'GOLD',
    )
    if (hasChallengeMilestone) {
      const wasLoaded = membership.loaded
      const prevCredits = membership.aiCredits
      const updated = await membership.fetchStatus()
      const gained = wasLoaded && updated ? updated.aiCredits - prevCredits : 0
      if (gained > 0) {
        toast.success(`공식 챌린지 달성 보상으로 AI 크레딧 +${gained}회가 적립되었어요! 🪙`)
      }
    }

    if (seq !== problemSeq) return
    submitResult.value = data
    stopTimer()
    const conceptRes = await getProblemConcepts(targetProblemId)
    if (seq !== problemSeq) return
    concepts.value = conceptRes.data ?? []
  } catch (error) {
    if (seq !== problemSeq) return
    submitError.value = getErrorMessage(error, '채점 요청에 실패했어요.')
  } finally {
    if (seq === problemSeq) {
      submitting.value = false
    }
  }
}

async function handleAskTutor() {
  tutorError.value = ''
  if (membership.loaded && !membership.canUseAi) {
    membership.openUpgradeModal()
    return
  }
  const seq = problemSeq
  tutorLoading.value = true
  tutorStageIdx.value = 0
  if (tutorStageTimer !== null) window.clearInterval(tutorStageTimer)
  tutorStageTimer = window.setInterval(() => {
    if (tutorStageIdx.value < TUTOR_STAGES.length - 1) {
      tutorStageIdx.value += 1
    }
  }, 3800)

  try {
    const { data } = await requestAiTutor({
      problemId: problemId.value,
      detailId: submitResult.value?.detailId ?? null,
      submittedAnswer: submitResult.value?.submittedAnswer || submittedAnswer.value.trim() || null,
      studentQuestion: tutorQuestion.value.trim() || null,
    })
    membership.fetchStatus() // 횟수는 이미 차감됐으므로 화면과 상관없이 갱신한다
    if (seq !== problemSeq) return
    tutorResult.value = data
    loadHistory()
  } catch (error) {
    if (seq !== problemSeq) return
    if (isQuotaExceededError(error)) {
      membership.fetchStatus()
      membership.openUpgradeModal(getErrorMessage(error))
      return
    }
    tutorError.value = getErrorMessage(error, 'AI 튜터 진단에 실패했어요. 잠시 후 다시 시도해 주세요.')
  } finally {
    if (seq === problemSeq) {
      tutorLoading.value = false
      if (tutorStageTimer !== null) {
        window.clearInterval(tutorStageTimer)
        tutorStageTimer = null
      }
    }
  }
}

function onSelectVisionFile(event) {
  visionError.value = ''
  const file = event.target.files?.[0]
  if (!file) return

  const isImageMime = file.type.startsWith('image/')
  const isImageExt = /\.(jpe?g|png|webp|heic|heif)$/i.test(file.name || '')
  if (!isImageMime && !isImageExt) {
    visionError.value = '이미지 파일(JPG, PNG, WEBP)만 업로드할 수 있어요.'
    return
  }
  if (file.size > 25 * 1024 * 1024) {
    visionError.value = '이미지 크기는 25MB 이하만 선택할 수 있어요.'
    return
  }
  clearVisionFile()
  visionFile.value = file
  visionPreviewUrl.value = URL.createObjectURL(file)
}

function rotateVisionImage(delta) {
  visionRotation.value = (visionRotation.value + delta + 360) % 360
}

function clearVisionFile() {
  if (visionPreviewUrl.value) {
    URL.revokeObjectURL(visionPreviewUrl.value)
  }
  if (visionCameraInputRef.value) visionCameraInputRef.value.value = ''
  if (visionAlbumInputRef.value) visionAlbumInputRef.value.value = ''
  visionFile.value = null
  visionPreviewUrl.value = ''
  visionRotation.value = 0
}

async function prepareUploadImage(file, degrees) {
  const normalized = ((degrees % 360) + 360) % 360
  const isStandardType = ['image/jpeg', 'image/jpg', 'image/png', 'image/webp'].includes(file.type)
  const MAX_SIDE = 2000

  // 회전 없고, 표준 포맷이며 2.5MB 이하이면 그대로 전송
  if (normalized === 0 && isStandardType && file.size <= 2.5 * 1024 * 1024) {
    return file
  }

  const objectUrl = URL.createObjectURL(file)
  try {
    const img = await new Promise((resolve, reject) => {
      const el = new Image()
      el.onload = () => resolve(el)
      el.onerror = () =>
        reject(new Error('이미지 형식을 브라우저에서 읽을 수 없어요. JPG/PNG 사진으로 선택해 주세요.'))
      el.src = objectUrl
    })

    const swap = normalized === 90 || normalized === 270
    const rawW = swap ? img.naturalHeight : img.naturalWidth
    const rawH = swap ? img.naturalWidth : img.naturalHeight
    const scale = Math.min(1, MAX_SIDE / Math.max(rawW, rawH))

    const canvas = document.createElement('canvas')
    canvas.width = Math.max(1, Math.round(rawW * scale))
    canvas.height = Math.max(1, Math.round(rawH * scale))

    const ctx = canvas.getContext('2d')
    ctx.translate(canvas.width / 2, canvas.height / 2)
    ctx.rotate((normalized * Math.PI) / 180)
    ctx.drawImage(
      img,
      -(img.naturalWidth * scale) / 2,
      -(img.naturalHeight * scale) / 2,
      img.naturalWidth * scale,
      img.naturalHeight * scale,
    )

    const outputType = file.type === 'image/png' ? 'image/png' : 'image/jpeg'
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, outputType, 0.88))
    if (!blob) return file
    const ext = outputType === 'image/png' ? 'png' : 'jpg'
    return new File([blob], `handwriting.${ext}`, { type: outputType })
  } finally {
    URL.revokeObjectURL(objectUrl)
  }
}

async function handleVisionGrade() {
  const seq = problemSeq
  const targetProblemId = problemId.value
  const mode = visionInputMode.value
  const selectedFile = visionFile.value
  const rotation = visionRotation.value
  const detailId = submitResult.value?.detailId ?? null
  const answerText = visionAnswer.value.trim() || submittedAnswer.value.trim() || undefined

  visionError.value = ''
  if (membership.loaded && !membership.canUseAi) {
    membership.openUpgradeModal()
    return
  }

  let uploadImage = null
  if (mode === 'pad') {
    uploadImage = await handwritingPadRef.value?.exportImageFile(`solve-${targetProblemId}.png`)
    if (seq !== problemSeq) return
    if (!uploadImage) {
      visionError.value = '웹 연습장에 풀이 과정을 먼저 작성해 주세요.'
      return
    }
  } else if (!selectedFile) {
    visionError.value = '손글씨 풀이 사진을 먼저 선택해 주세요.'
    return
  }

  visionLoading.value = true
  visionStageIdx.value = 0
  if (visionStageTimer !== null) window.clearInterval(visionStageTimer)
  visionStageTimer = window.setInterval(() => {
    if (visionStageIdx.value < VISION_STAGES.length - 1) {
      visionStageIdx.value += 1
    }
  }, 4200)

  try {
    if (mode === 'upload') {
      uploadImage = await prepareUploadImage(selectedFile, rotation)
      if (seq !== problemSeq) return
    }
    const { data } = await requestVisionGrade({
      problemId: targetProblemId,
      image: uploadImage,
      detailId,
      submittedAnswer: answerText,
    })
    membership.fetchStatus() // 횟수는 이미 차감됐으므로 화면과 상관없이 갱신한다
    if (seq !== problemSeq) return
    visionResult.value = data
    loadHistory()
  } catch (error) {
    if (seq !== problemSeq) return
    if (isQuotaExceededError(error)) {
      membership.fetchStatus()
      membership.openUpgradeModal(getErrorMessage(error))
      return
    }
    visionError.value = getErrorMessage(error, '손글씨 Vision 채점에 실패했어요.')
  } finally {
    if (seq === problemSeq) {
      visionLoading.value = false
      if (visionStageTimer !== null) {
        window.clearInterval(visionStageTimer)
        visionStageTimer = null
      }
    }
  }
}

watch(problemId, loadProblemData)
watch(
  () => [route.query.tab, route.query.mode],
  () => {
    if (!loading.value && problem.value) {
      applyRouteTabQuery({ scroll: true })
    }
  },
)
onMounted(loadProblemData)
onBeforeUnmount(() => {
  stopTimer()
  stopStageTimers()
  clearVisionFile()
})
</script>

<template>
  <section class="solve-page">
    <!-- 상단 내비 & 타이머 -->
    <div class="top-nav">
      <RouterLink :to="{ name: 'problems' }" class="back-link">
        <span class="back-arrow" aria-hidden="true">←</span>
        문제은행으로
      </RouterLink>
      <div v-if="problem" class="top-right">
        <button type="button" class="pad-jump-btn" @click="openClinicTab('vision', 'pad')">
          ✏️ 웹 연습장
        </button>
        <div class="timer-pill" aria-live="off">
          <span class="timer-dot" aria-hidden="true"></span>
          <span>풀이 시간</span>
          <strong>{{ formattedTimer }}</strong>
        </div>
      </div>
    </div>

    <!-- 초기 로딩 스켈레톤 -->
    <div v-if="loading" class="card loading-card">
      <div class="skeleton" style="height: 24px; width: 48%; margin-bottom: 16px"></div>
      <div class="skeleton" style="height: 110px; width: 100%; margin-bottom: 18px"></div>
      <div class="choices-grid">
        <div v-for="n in 4" :key="n" class="skeleton" style="height: 54px"></div>
      </div>
    </div>

    <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <template v-else-if="problem">
      <!-- 1. 문제 본문 카드 -->
      <article class="card problem-card">
        <div class="meta-bar">
          <span class="tag tag-school">
            {{ problem.school }} {{ problem.grade }} {{ problem.semester }}
          </span>
          <span class="tag tag-category">{{ problem.category }}</span>
          <span class="tag tag-diff">난이도 {{ problem.difficulty }}</span>
          <span class="tag tag-concept">
            <MathContent :content="problem.conceptName" inline />
          </span>
          <span class="problem-code">#{{ problem.problemId }}</span>
          <button v-if="auth.isLoggedIn" type="button" class="report-problem-btn" @click="problemReportOpen = true">
            문제 오류 신고
          </button>
        </div>

        <p v-if="problem.achievementStandard" class="standard-text">
          성취기준 · {{ problem.achievementStandard }}
        </p>

        <div class="question-box">
          <MathContent :content="problem.questionText" mode="html" />
        </div>

        <!-- 객관식 보기 선택 / 주관식 입력 -->
        <div v-if="parsedChoices.length > 0" class="choices-grid">
          <button v-for="choice in parsedChoices" :key="choice.symbol" type="button" class="choice-btn"
            :class="{ selected: submittedAnswer === choice.symbol }" @click="submittedAnswer = choice.symbol">
            <span class="choice-symbol">{{ choice.symbol }}</span>
            <MathContent :content="choice.text" class="choice-text" />
          </button>
        </div>

        <div v-else class="subjective-box">
          <MathContent v-if="problem.choices" :content="problem.choices" class="raw-choices" />
          <label class="subj-label">
            <span class="subj-caption">내 답안 입력</span>
            <input v-model="submittedAnswer" type="text" class="input" placeholder="정답을 입력하세요 (예: 12, 3/4, x=2, y=1)"
              @keyup.enter="auth.isLoggedIn && !submitting && handleSubmit()" />
          </label>
        </div>

        <p v-if="submitError" class="alert alert-error" role="alert">{{ submitError }}</p>

        <div class="submit-bar">
          <label class="checkbox-label">
            <input v-model="addToWrongNote" type="checkbox" class="check-input" />
            <span>오답 시 오답노트에 자동 등록</span>
          </label>

          <div class="submit-actions">
            <RouterLink v-if="!auth.isLoggedIn" :to="{ name: 'login', query: { redirect: route.fullPath } }"
              class="btn btn-primary submit-btn">
              로그인하고 채점하기
            </RouterLink>
            <button v-else type="button" class="btn btn-primary submit-btn" :disabled="submitting"
              @click="handleSubmit">
              {{ submitting ? '자동 채점 중…' : '답안 제출 · 자동 채점' }}
            </button>
          </div>
        </div>
      </article>

      <!-- 2. 채점 결과 & 모범 해설 -->
      <article v-if="submitResult" class="card result-card"
        :class="submitResult.correct ? 'result-correct' : 'result-wrong'">
        <div class="result-head">
          <div class="result-copy">
            <span class="result-badge" :class="submitResult.correct ? 'rb-ok' : 'rb-wrong'">
              {{ submitResult.correct ? '정답' : '오답' }}
            </span>
            <strong class="result-title">
              {{ submitResult.correct ? '정확히 해결했어요!' : '선수 개념과 풀이 과정을 점검해 보세요.' }}
            </strong>
            <div class="result-answers">
              <span>
                제출 답안
                <strong>
                  <MathContent :content="submitResult.submittedAnswer" inline />
                </strong>
              </span>
              <span class="ans-divider" aria-hidden="true">·</span>
              <span>
                정답
                <strong>
                  <MathContent :content="submitResult.correctAnswer" inline />
                </strong>
              </span>
            </div>
          </div>

          <div class="result-cta">
            <RouterLink v-if="!submitResult.correct && submitResult.wrongNote"
              :to="{ name: 'wrong-note-detail', params: { detailId: submitResult.detailId } }"
              class="btn btn-primary btn-sm">
              오답 처방전 열기
            </RouterLink>
            <button type="button" class="btn btn-secondary btn-sm" @click="openClinicTab('tutor')">
              AI 튜터 질문
            </button>
            <button type="button" class="btn btn-secondary btn-sm" @click="openClinicTab('vision', 'pad')">
              손글씨 첨삭
            </button>
          </div>
        </div>

        <div v-if="submitResult.solution" class="solution-box">
          <h3 class="sub-title">모범 해설</h3>
          <MathContent :content="submitResult.solution" mode="html" />
        </div>
      </article>

      <!-- 3. 하단 3탭 클리닉 패널 -->
      <section ref="clinicCardRef" class="card clinic-card">
        <div class="tab-bar" role="tablist">
          <button type="button" role="tab" :aria-selected="activeTab === 'concepts'" class="tab-btn"
            :class="{ active: activeTab === 'concepts' }" @click="activeTab = 'concepts'">
            선수 개념 · 추천
          </button>
          <button type="button" role="tab" :aria-selected="activeTab === 'tutor'" class="tab-btn tab-ai"
            :class="{ active: activeTab === 'tutor' }" @click="activeTab = 'tutor'">
            AI 개념 역추적 튜터
          </button>
          <button type="button" role="tab" :aria-selected="activeTab === 'vision'" class="tab-btn tab-ai"
            :class="{ active: activeTab === 'vision' }" @click="activeTab = 'vision'">
            손글씨 Vision 채점
          </button>
        </div>

        <!-- TAB 1: 선수 개념 구멍 지도 + 쌍둥이/징검다리 추천 -->
        <div v-if="activeTab === 'concepts'" class="tab-panel">
          <ConceptTreePanel :nodes="concepts" />

          <div class="recommend-grid">
            <div class="recommend-col">
              <div class="rec-col-head">
                <h3 class="sub-title">쌍둥이 문제</h3>
                <span class="rec-sub">동일 개념 다지기</span>
              </div>
              <p v-if="!recommend.twinProblems?.length" class="empty-sm">추천 쌍둥이 문제가 없습니다.</p>
              <ul v-else class="rec-list">
                <li v-for="p in recommend.twinProblems" :key="p.problemId">
                  <RouterLink :to="{ name: 'problem-solve', params: { problemId: p.problemId } }" class="rec-link">
                    <span class="rec-badge">{{ p.difficulty }}</span>
                    <span class="rec-title">
                      <span class="rec-id">#{{ p.problemId }}</span>
                      <MathContent :content="p.conceptName" inline />
                    </span>
                    <span class="rec-go">풀기 →</span>
                  </RouterLink>
                </li>
              </ul>
            </div>

            <div class="recommend-col">
              <div class="rec-col-head">
                <h3 class="sub-title">징검다리 문제</h3>
                <span class="rec-sub">선수 개념 쉬운 워밍업</span>
              </div>
              <p v-if="!recommend.steppingStoneProblems?.length" class="empty-sm">
                추천 징검다리 문제가 없습니다.
              </p>
              <ul v-else class="rec-list">
                <li v-for="p in recommend.steppingStoneProblems" :key="p.problemId">
                  <RouterLink :to="{ name: 'problem-solve', params: { problemId: p.problemId } }" class="rec-link">
                    <span class="rec-badge rec-step">{{ p.difficulty }}</span>
                    <span class="rec-title">
                      <span class="rec-id">#{{ p.problemId }}</span>
                      <MathContent :content="p.conceptName" inline />
                    </span>
                    <span class="rec-go">풀기 →</span>
                  </RouterLink>
                </li>
              </ul>
            </div>
          </div>
        </div>

        <!-- TAB 2: AI RAG 튜터 -->
        <div v-else-if="activeTab === 'tutor'" class="tab-panel">
          <div v-if="!auth.isLoggedIn" class="login-guide">
            <p>로그인하면 지식 그래프 기반 AI 튜터에게 개념 진단과 단계별 풀이를 받을 수 있어요.</p>
            <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }" class="btn btn-primary btn-sm">
              로그인하고 질문하기
            </RouterLink>
          </div>

          <template v-else>
            <div v-if="membership.status" class="ai-quota-bar"
              :class="{ 'is-pro': membership.isPro, 'is-empty': !membership.canUseAi }">
              <span class="quota-text">{{ membership.quotaChipText }}</span>
              <RouterLink :to="{ name: 'pricing' }" class="quota-link">
                {{ membership.isPro ? '멤버십 관리 →' : '무제한 업그레이드 →' }}
              </RouterLink>
            </div>

            <div class="ai-form">
              <textarea v-model="tutorQuestion" class="input textarea" rows="3"
                placeholder="막히는 부분을 자유롭게 적어보세요. 비워두고 눌러도 오답 원인과 단계별 풀이를 자동으로 진단해 드려요."></textarea>
              <div class="ai-form-foot">
                <span class="hint">지식 그래프 선수 개념 트리를 근거로 교육과정에 맞춰 해설합니다.</span>
                <button type="button" class="btn btn-ai" :disabled="tutorLoading" @click="handleAskTutor">
                  {{ tutorLoading ? 'AI 튜터 진단 중…' : 'AI 튜터 진단받기' }}
                </button>
              </div>
            </div>

            <!-- AI 튜터 단계별 로딩 UX -->
            <div v-if="tutorLoading" class="ai-loading-card" role="status" aria-live="polite">
              <div class="ai-loading-head">
                <span class="spinner" aria-hidden="true"></span>
                <div>
                  <strong>{{ TUTOR_STAGES[tutorStageIdx] }}</strong>
                  <span class="loading-step-meta">
                    단계 {{ tutorStageIdx + 1 }} / {{ TUTOR_STAGES.length }} · 보통 10~20초 소요됩니다
                  </span>
                </div>
              </div>
              <div class="loading-skeletons">
                <div class="skeleton" style="height: 16px; width: 42%"></div>
                <div class="skeleton" style="height: 14px; width: 95%"></div>
                <div class="skeleton" style="height: 14px; width: 84%"></div>
                <div class="skeleton" style="height: 14px; width: 68%"></div>
              </div>
            </div>

            <p v-if="tutorError" class="alert alert-error" role="alert">{{ tutorError }}</p>

            <div v-if="tutorResult && !tutorLoading" class="ai-output">
              <div class="ai-output-head">
                <strong>AI 튜터 진단 결과</strong>
                <span class="model-badge">{{ tutorResult.usedModel }}</span>
              </div>
              <MarkdownMath :content="tutorResult.aiFeedback" />
            </div>
          </template>
        </div>

        <!-- TAB 3: 손글씨 Vision 채점 (웹 연습장 + 사진 업로드) -->
        <div v-else class="tab-panel">
          <div v-if="!auth.isLoggedIn" class="login-guide">
            <p>
              로그인하면 웹 연습장에 직접 쓰거나 공책 풀이 사진을 올려 과정 부분점수와 오류 단계를 첨삭받을 수 있어요.
            </p>
            <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }" class="btn btn-primary btn-sm">
              로그인하고 손글씨 채점하기
            </RouterLink>
          </div>

          <template v-else>
            <div v-if="membership.status" class="ai-quota-bar"
              :class="{ 'is-pro': membership.isPro, 'is-empty': !membership.canUseAi }">
              <span class="quota-text">{{ membership.quotaChipText }}</span>
              <RouterLink :to="{ name: 'pricing' }" class="quota-link">
                {{ membership.isPro ? '멤버십 관리 →' : '무제한 업그레이드 →' }}
              </RouterLink>
            </div>

            <div class="vision-form">
              <!-- 입력 방식 전환 스위치 -->
              <div class="vision-mode-bar" role="tablist" aria-label="풀이 입력 방식">
                <button type="button" role="tab" :aria-selected="visionInputMode === 'pad'" class="vmode-btn"
                  :class="{ active: visionInputMode === 'pad' }" @click="visionInputMode = 'pad'">
                  ✏️ 웹 손글씨 · 수식 연습장
                </button>
                <button type="button" role="tab" :aria-selected="visionInputMode === 'upload'" class="vmode-btn"
                  :class="{ active: visionInputMode === 'upload' }" @click="visionInputMode = 'upload'">
                  📸 공책 사진 업로드 (카메라·앨범)
                </button>
              </div>

              <!-- 모드 A: 웹 손글씨 + 수식 입력 연습장 (v-show로 전환 시 필기 보존) -->
              <div v-show="visionInputMode === 'pad'">
                <HandwritingPad ref="handwritingPadRef" :disabled="visionLoading" @change="padHasContent = $event" />
              </div>

              <!-- 모드 B: 기존 공책 사진 촬영 / 앨범 업로드 -->
              <div v-show="visionInputMode === 'upload'" class="upload-mode-wrap">
                <div class="upload-dropzone" :class="{ 'has-file': Boolean(visionFile) }">
                  <input ref="visionCameraInputRef" type="file" accept="image/*" capture="environment" class="sr-only"
                    @change="onSelectVisionFile" />
                  <input ref="visionAlbumInputRef" type="file" accept="image/jpeg,image/png,image/webp" class="sr-only"
                    @change="onSelectVisionFile" />

                  <span class="upload-icon" aria-hidden="true">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                      <path d="M4 7h3l2-2h6l2 2h3a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z" />
                      <circle cx="12" cy="13" r="3.5" />
                    </svg>
                  </span>

                  <div class="upload-copy">
                    <strong>
                      {{ visionFile ? visionFile.name : '손글씨 풀이 사진 촬영 또는 선택' }}
                    </strong>
                    <span>JPG · PNG · WEBP (최대 25MB · 자동 압축) · 회전하지 않아도 자동 보정 가능</span>
                  </div>

                  <div class="upload-btns">
                    <button type="button" class="btn btn-primary btn-sm" @click="visionCameraInputRef?.click()">
                      카메라 촬영
                    </button>
                    <button type="button" class="btn btn-secondary btn-sm" @click="visionAlbumInputRef?.click()">
                      앨범 선택
                    </button>
                  </div>
                </div>

                <div v-if="visionPreviewUrl" class="preview-box">
                  <div class="preview-stage">
                    <img :src="visionPreviewUrl" alt="손글씨 풀이 미리보기" class="preview-img"
                      :style="{ transform: `rotate(${visionRotation}deg)` }" />
                  </div>
                  <div class="preview-controls">
                    <p class="preview-guide">
                      수식이 정방향으로 읽히도록 회전해 주세요. <strong>(현재 {{ visionRotation }}°)</strong>
                    </p>
                    <div class="rotate-btns">
                      <button type="button" class="btn btn-secondary btn-sm" @click="rotateVisionImage(-90)">
                        ↺ 왼쪽 90°
                      </button>
                      <button type="button" class="btn btn-secondary btn-sm" @click="rotateVisionImage(90)">
                        ↻ 오른쪽 90°
                      </button>
                      <button type="button" class="btn btn-danger btn-sm" @click="clearVisionFile">
                        사진 제거
                      </button>
                    </div>
                  </div>
                </div>
              </div>

              <!-- 공통 제출 행 -->
              <div class="vision-submit-row">
                <input v-model="visionAnswer" type="text" class="input vision-ans-input"
                  placeholder="최종 답안 (선택 입력 — 풀이에서 자동 인식)" />
                <button type="button" class="btn btn-ai vision-submit-btn" :disabled="!canSubmitVision"
                  @click="handleVisionGrade">
                  {{
                    visionLoading
                      ? 'Vision 과정 채점 중…'
                      : visionInputMode === 'pad'
                        ? '연습장 풀이 Vision 채점 요청'
                        : '사진 풀이 Vision 채점 요청'
                  }}
                </button>
              </div>
            </div>

            <!-- Vision 채점 단계별 로딩 UX -->
            <div v-if="visionLoading" class="ai-loading-card" role="status" aria-live="polite">
              <div class="ai-loading-head">
                <span class="spinner" aria-hidden="true"></span>
                <div>
                  <strong>{{ VISION_STAGES[visionStageIdx] }}</strong>
                  <span class="loading-step-meta">
                    단계 {{ visionStageIdx + 1 }} / {{ VISION_STAGES.length }} · 보통 10~25초 소요됩니다
                  </span>
                </div>
              </div>
              <div class="loading-skeletons">
                <div class="skeleton" style="height: 22px; width: 35%"></div>
                <div class="skeleton" style="height: 14px; width: 92%"></div>
                <div class="skeleton" style="height: 14px; width: 86%"></div>
                <div class="skeleton" style="height: 14px; width: 72%"></div>
              </div>
            </div>

            <p v-if="visionError" class="alert alert-error" role="alert">{{ visionError }}</p>

            <div v-if="visionResult && !visionLoading" class="ai-output vision-output">
              <div class="vision-score-bar">
                <div class="score-circle">
                  <span class="score-num">{{ visionResult.partialScore }}</span>
                  <span class="score-unit">/ 100점</span>
                </div>
                <div class="score-summary">
                  <div class="score-badges">
                    <span class="pill" :class="visionResult.correct ? 'pill-ok' : 'pill-warn'">
                      {{ visionResult.correct ? '최종 정답' : '과정 보완 필요' }}
                    </span>
                    <span class="model-badge">{{ visionResult.usedModel }}</span>
                  </div>
                  <p v-if="visionResult.errorStep" class="error-step">
                    최초 오류 단계: <strong>{{ visionResult.errorStep }}</strong>
                  </p>
                </div>
              </div>

              <div class="ocr-box">
                <h4 class="sub-title">OCR로 읽은 내 풀이 원문</h4>
                <pre class="ocr-pre">{{ visionResult.ocrExtractedText }}</pre>
              </div>

              <div class="feedback-box">
                <h4 class="sub-title">줄 단위 과정 첨삭</h4>
                <MarkdownMath :content="visionResult.aiFeedback" />
              </div>
            </div>
          </template>
        </div>

        <!-- 과거 이력 (로그인 시) -->
        <div v-if="auth.isLoggedIn && coachingHistory.length > 0" class="history-section">
          <h3 class="sub-title">이 문제의 최근 AI 코칭 · 첨삭 이력 ({{ coachingHistory.length }})</h3>
          <ul class="history-list">
            <li v-for="item in coachingHistory" :key="item.coachingId" class="history-item">
              <div class="history-head">
                <span class="pill" :class="item.coachingType === 'VISION_GRADING' ? 'pill-vision' : 'pill-tutor'">
                  {{
                    item.coachingType === 'VISION_GRADING'
                      ? `Vision 채점 (${item.partialScore ?? 0}점)`
                      : 'AI 튜터'
                  }}
                </span>
                <span class="history-date">{{ formatDateTime(item.createdAt) }}</span>
              </div>
              <details>
                <summary class="history-summary">첨삭 내용 펼쳐보기</summary>
                <pre v-if="item.ocrExtractedText" class="ocr-pre ocr-mini">{{ item.ocrExtractedText }}</pre>
                <MarkdownMath :content="item.aiFeedback" />
              </details>
            </li>
          </ul>
        </div>
      </section>
    </template>
    <ProblemReportModal v-if="problem" v-model:open="problemReportOpen" :problem-id="problem.problemId" />
  </section>
</template>

<style scoped>
.solve-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

/* ───── 상단 바 ───── */
.top-nav {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.top-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.pad-jump-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 13px;
  border-radius: 999px;
  border: 1px solid #ddd6fe;
  background: #f5f3ff;
  color: var(--color-ai, #6d28d9);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: background-color 0.15s ease, transform 0.12s ease;
}

.pad-jump-btn:hover {
  background: #ede9fe;
  transform: translateY(-1px);
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 999px;
  color: var(--color-text-sub);
  font-size: 14px;
  font-weight: 600;
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
}

.back-link:hover {
  background: var(--color-surface);
  color: var(--color-primary);
}

.timer-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 6px 14px;
  border-radius: 999px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  box-shadow: var(--shadow-xs);
  font-size: 13px;
  color: var(--color-text-sub);
  font-variant-numeric: tabular-nums;
}

.timer-pill strong {
  color: var(--color-text);
  font-weight: 800;
}

.timer-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: var(--color-success);
}

/* ───── 1. 문제 카드 ───── */
.meta-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
  margin-bottom: 10px;
}

.tag {
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.tag-school {
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
}

.tag-category {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.tag-diff {
  background: var(--color-warn-bg);
  color: var(--color-warn);
}

.tag-concept {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.problem-code {
  margin-left: auto;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--color-text-muted);
}

.report-problem-btn {
  padding: 0;
  border: none;
  background: none;
  color: var(--color-text-muted);
  font: inherit;
  font-size: 12.5px;
  text-decoration: underline;
  cursor: pointer;
}

.report-problem-btn:hover {
  color: var(--color-text-sub);
}

.standard-text {
  margin: 0 0 14px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.question-box {
  padding: 22px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: #fafcff;
  margin-bottom: 20px;
  font-size: 16px;
  line-height: 1.75;
  overflow-x: auto;
}

.choices-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 20px;
}

.choice-btn {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 54px;
  padding: 12px 16px;
  border: 1.5px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease,
    box-shadow 0.15s ease,
    transform 0.1s ease;
}

.choice-btn:hover {
  border-color: var(--color-primary-border);
  background: #fafcff;
}

.choice-btn:active {
  transform: scale(0.99);
}

.choice-btn.selected {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  box-shadow: 0 0 0 3px rgba(47, 84, 235, 0.12);
}

.choice-symbol {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  font-weight: 800;
  color: var(--color-primary);
  flex-shrink: 0;
}

.choice-text {
  min-width: 0;
  overflow-x: auto;
}

.subjective-box {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-bottom: 20px;
}

.raw-choices {
  padding: 12px 14px;
  border-radius: 10px;
  background: var(--color-bg);
  font-size: 14px;
  overflow-x: auto;
}

.subj-label {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.subj-caption {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-text-sub);
}

.submit-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.checkbox-label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 500;
  color: var(--color-text-sub);
  cursor: pointer;
}

.check-input {
  width: 17px;
  height: 17px;
  accent-color: var(--color-primary);
}

/* ───── 2. 채점 결과 카드 ───── */
.result-correct {
  border-color: #a7f3d0;
  background: linear-gradient(180deg, #f0fdf7 0%, #ffffff 100%);
}

.result-wrong {
  border-color: #fecaca;
  background: linear-gradient(180deg, #fef2f2 0%, #ffffff 100%);
}

.result-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
}

.result-copy {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.result-badge {
  align-self: flex-start;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 800;
}

.rb-ok {
  background: var(--color-success);
  color: #ffffff;
}

.rb-wrong {
  background: var(--color-danger);
  color: #ffffff;
}

.result-title {
  font-size: 18px;
  font-weight: 800;
}

.result-answers {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: var(--color-text-sub);
}

.result-answers strong {
  color: var(--color-text);
  margin-left: 4px;
}

.ans-divider {
  color: var(--color-border-strong);
}

.result-cta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.solution-box {
  margin-top: 16px;
  padding: 18px;
  border-radius: 12px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  overflow-x: auto;
}

.sub-title {
  margin: 0 0 10px;
  font-size: 15.5px;
  font-weight: 800;
}

/* ───── 3. 하단 클리닉 3탭 ───── */
.tab-bar {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  padding: 6px;
  border-radius: 14px;
  background: var(--color-bg);
  margin-bottom: 20px;
}

.tab-btn {
  min-height: 42px;
  padding: 8px 12px;
  border: 1px solid transparent;
  border-radius: 10px;
  background: transparent;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    color 0.15s ease,
    box-shadow 0.15s ease;
}

.tab-btn:hover {
  color: var(--color-text);
}

.tab-btn.active {
  background: var(--color-surface);
  color: var(--color-primary);
  border-color: var(--color-border);
  box-shadow: var(--shadow-xs);
}

.tab-btn.tab-ai.active {
  color: var(--color-ai);
}

.tab-panel {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.recommend-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  padding-top: 18px;
  border-top: 1px solid var(--color-border);
}

.rec-col-head {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 10px;
}

.rec-col-head .sub-title {
  margin: 0;
}

.rec-sub {
  font-size: 12.5px;
  color: var(--color-text-muted);
}

.rec-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.rec-link {
  display: flex;
  align-items: center;
  gap: 9px;
  min-height: 46px;
  padding: 10px 14px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-surface);
  color: var(--color-text);
  font-size: 14px;
  transition:
    border-color 0.15s ease,
    transform 0.12s ease;
}

.rec-link:hover {
  border-color: var(--color-primary);
  transform: translateX(2px);
}

.rec-badge {
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-size: 11px;
  font-weight: 800;
  flex-shrink: 0;
}

.rec-step {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.rec-id {
  color: var(--color-text-muted);
  font-weight: 700;
  margin-right: 4px;
}

.rec-title {
  flex: 1;
  min-width: 0;
}

.rec-go {
  font-weight: 700;
  color: var(--color-primary);
  font-size: 13px;
  white-space: nowrap;
}

.empty-sm {
  margin: 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
}

.login-guide {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 28px 20px;
  border-radius: 14px;
  background: var(--color-bg);
  text-align: center;
  color: var(--color-text-sub);
}

.login-guide p {
  margin: 0;
  font-size: 14.5px;
}

/* ───── AI 튜터 & Vision 공통 ───── */
.ai-form,
.vision-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.vision-mode-bar {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px;
  padding: 5px;
  border-radius: 12px;
  border: 1px solid var(--color-border);
  background: var(--color-bg);
}

.vmode-btn {
  min-height: 38px;
  padding: 6px 12px;
  border: 1px solid transparent;
  border-radius: 9px;
  background: transparent;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background-color 0.14s ease, color 0.14s ease, box-shadow 0.14s ease;
}

.vmode-btn:hover {
  color: var(--color-text);
}

.vmode-btn.active {
  background: var(--color-surface);
  color: var(--color-ai, #6d28d9);
  border-color: #ddd6fe;
  box-shadow: var(--shadow-xs);
}

.upload-mode-wrap {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.textarea {
  height: auto;
  min-height: 92px;
  padding: 12px 14px;
  resize: vertical;
  line-height: 1.65;
}

.ai-form-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.hint {
  font-size: 13px;
  color: var(--color-text-sub);
}

.btn-ai {
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
  box-shadow: 0 6px 16px -6px rgba(109, 40, 217, 0.45);
}

.btn-ai:hover:not(:disabled) {
  filter: brightness(1.06);
  box-shadow: 0 10px 20px -6px rgba(109, 40, 217, 0.55);
}

/* AI 단계별 로딩 카드 */
.ai-loading-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 20px;
  border: 1px solid #ddd6fe;
  border-radius: 14px;
  background: linear-gradient(180deg, #f8f5ff 0%, #ffffff 100%);
}

.ai-loading-head {
  display: flex;
  align-items: center;
  gap: 14px;
}

.ai-loading-head strong {
  display: block;
  font-size: 15px;
  color: var(--color-ai);
}

.loading-step-meta {
  display: block;
  margin-top: 2px;
  font-size: 12.5px;
  color: var(--color-text-sub);
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.spinner {
  width: 26px;
  height: 26px;
  border-radius: 999px;
  border: 3px solid #ddd6fe;
  border-top-color: var(--color-ai);
  animation: spin 0.85s linear infinite;
  flex-shrink: 0;
}

.loading-skeletons {
  display: flex;
  flex-direction: column;
  gap: 9px;
}

/* Vision 드롭존 */
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  border: 0;
}

.upload-dropzone {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
  border: 1.5px dashed var(--color-border-strong);
  border-radius: 14px;
  background: #fafcff;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease;
}

.upload-dropzone:hover,
.upload-dropzone.has-file {
  border-color: var(--color-ai);
  background: var(--color-ai-soft);
}

.upload-btns {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

@media (max-width: 640px) {
  .upload-btns {
    width: 100%;
  }

  .upload-btns .btn {
    flex: 1;
  }
}

.upload-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  color: var(--color-ai);
  flex-shrink: 0;
}

.upload-icon svg {
  width: 22px;
  height: 22px;
}

.upload-copy {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.upload-copy strong {
  font-size: 14.5px;
  color: var(--color-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.upload-copy span {
  font-size: 12.5px;
  color: var(--color-text-sub);
}

.vision-submit-row {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.vision-ans-input {
  flex: 1;
  min-width: 200px;
}

.preview-box {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
  padding: 16px;
  border-radius: 14px;
  border: 1px solid var(--color-border);
  background: var(--color-bg);
}

.preview-stage {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 220px;
  height: 220px;
  border-radius: 12px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  overflow: hidden;
  flex-shrink: 0;
}

.preview-img {
  max-width: 192px;
  max-height: 192px;
  object-fit: contain;
  transition: transform 0.2s ease;
}

.preview-controls {
  display: flex;
  flex-direction: column;
  gap: 10px;
  flex: 1;
  min-width: 200px;
}

.preview-guide {
  margin: 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
}

.rotate-btns {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.ai-output {
  padding: 20px;
  border-radius: 14px;
  border: 1px solid var(--color-border);
  background: #fafcff;
}

.ai-output-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.ai-quota-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding: 9px 14px;
  border-radius: 10px;
  border: 1px solid #ddd6fe;
  background: #f8f5ff;
  font-size: 13px;
}

.ai-quota-bar.is-pro {
  border-color: #c4b5fd;
  background: linear-gradient(90deg, #eff6ff 0%, #f5f3ff 100%);
}

.ai-quota-bar.is-empty {
  border-color: #fecaca;
  background: #fef2f2;
}

.quota-text {
  font-weight: 700;
  color: var(--color-ai, #6d28d9);
}

.ai-quota-bar.is-empty .quota-text {
  color: var(--color-danger);
}

.quota-link {
  font-weight: 800;
  color: var(--color-primary);
  white-space: nowrap;
}

.model-badge {
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 11.5px;
  font-weight: 700;
}

.vision-score-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;
}

.score-circle {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 80px;
  height: 80px;
  border-radius: 50%;
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
  flex-shrink: 0;
  box-shadow: 0 8px 18px -6px rgba(109, 40, 217, 0.45);
}

.score-num {
  font-size: 25px;
  font-weight: 800;
  line-height: 1;
}

.score-unit {
  font-size: 11px;
  opacity: 0.9;
  margin-top: 2px;
}

.score-badges {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
  margin-bottom: 6px;
}

.error-step {
  margin: 0;
  font-size: 14px;
  color: var(--color-danger);
}

.ocr-box,
.feedback-box {
  margin-top: 14px;
  padding: 16px;
  border-radius: 12px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  overflow-x: auto;
}

.ocr-pre {
  margin: 0;
  white-space: pre-wrap;
  font-family: inherit;
  font-size: 14px;
  line-height: 1.65;
}

.ocr-mini {
  margin: 8px 0;
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--color-bg);
}

.pill {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.pill-ok {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.pill-warn {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.pill-vision {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.pill-tutor {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.history-section {
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px solid var(--color-border);
}

.history-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.history-item {
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-bg);
}

.history-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.history-date {
  font-size: 12px;
  color: var(--color-text-muted);
}

.history-summary {
  cursor: pointer;
  font-size: 13.5px;
  font-weight: 700;
  color: var(--color-primary);
  margin-bottom: 8px;
}

.btn-sm {
  min-height: 36px;
  padding: 0 13px;
  font-size: 13px;
}



/* ───── 모바일 최적화 ───── */
@media (max-width: 768px) {
  .recommend-grid {
    grid-template-columns: 1fr;
  }

  .tab-bar {
    grid-template-columns: 1fr;
    gap: 5px;
  }

  .tab-btn {
    min-height: 40px;
  }
}

@media (max-width: 640px) {
  .question-box {
    padding: 16px 14px;
    font-size: 15px;
  }

  .choices-grid {
    grid-template-columns: 1fr;
  }

  .vision-mode-bar {
    grid-template-columns: 1fr;
  }

  .submit-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .submit-actions,
  .submit-btn,
  .ai-form-foot .btn,
  .vision-submit-btn {
    width: 100%;
  }

  .result-cta {
    width: 100%;
  }

  .result-cta .btn {
    flex: 1;
  }

  .upload-dropzone {
    flex-direction: column;
    text-align: center;
    padding: 18px 14px;
  }

  .upload-copy strong {
    white-space: normal;
  }

  .preview-stage {
    width: 100%;
    max-width: 260px;
    margin: 0 auto;
  }
}
</style>
