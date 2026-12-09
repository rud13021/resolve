import http from './http'

const AI_TIMEOUT = 65000

/** AI 선수 개념 역추적 RAG 튜터 진단 */
export const requestAiTutor = (payload) =>
  http.post('/api/ai/tutor', payload, { timeout: AI_TIMEOUT })

/**
 * 손글씨 풀이 노트 Vision 채점 & 단계별 첨삭
 * @param {{ problemId: number, image: File, detailId?: number, submittedAnswer?: string }} params
 */
export const requestVisionGrade = ({ problemId, image, detailId, submittedAnswer }) => {
  const formData = new FormData()
  formData.append('problemId', String(problemId))
  formData.append('image', image)
  if (detailId != null) formData.append('detailId', String(detailId))
  if (submittedAnswer) formData.append('submittedAnswer', submittedAnswer)

  return http.post('/api/ai/vision-grade', formData, { timeout: AI_TIMEOUT })
}

/** 내 AI 코칭 · Vision 채점 이력 목록 */
export const getCoachingLogs = (params) => http.get('/api/ai/coaching-logs', { params })

/** AI 코칭 · Vision 채점 이력 단건 상세 */
export const getCoachingLog = (coachingId) => http.get(`/api/ai/coaching-logs/${coachingId}`)

/** AI 주간 메타인지 리포트 생성 */
export const generateWeeklyReport = (days = 7) =>
  http.post('/api/ai/reports/weekly', { days }, { timeout: AI_TIMEOUT })

/** 내 주간 메타인지 리포트 목록 */
export const getWeeklyReports = () => http.get('/api/ai/reports/weekly')

/** 주간 메타인지 리포트 단건 상세 */
export const getWeeklyReport = (reportId) => http.get(`/api/ai/reports/weekly/${reportId}`)
