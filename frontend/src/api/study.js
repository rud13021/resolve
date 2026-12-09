import http from './http'

/** 내 일일 학습 기록 목록 */
export const getStudyLogs = (params) => http.get('/api/study-logs', { params })

/** 학습 기록 상세 */
export const getStudyLogDetail = (logId) => http.get(`/api/study-logs/${logId}`)

/** 학습 세션 생성 */
export const createStudyLog = (payload) => http.post('/api/study-logs', payload)

/** 학습 세션 수정 (studyDate · title · memo) */
export const updateStudyLog = (logId, payload) => http.put(`/api/study-logs/${logId}`, payload)

/** 학습 세션 삭제 */
export const deleteStudyLog = (logId) => http.delete(`/api/study-logs/${logId}`)

/** 문제 답안 제출 & 자동 채점 */
export const submitProblem = (payload) => http.post('/api/study-logs/submit', payload)

/** 3분 개념 진단 일괄 제출 */
export const submitDiagnostic = (payload) => http.post('/api/study-logs/diagnostic-submit', payload)
