import http from './http'

/** 문제 목록 조회 (학교급 · 학년 · 영역 · 난이도 · 유형 · 개념ID · 키워드 · 페이징) */
export const getProblems = (params) => http.get('/api/problems', { params })

/** 문제 필터 메타데이터 (schools, categories, difficulties, problemTypes) */
export const getProblemFilters = () => http.get('/api/problems/filters')

/** 3분 빠른 개념 진단 5문항 추출 */
export const getDiagnosticSet = (school) =>
  http.get('/api/problems/diagnostic', { params: school ? { school } : undefined })

/** 문제 상세 조회 (includeAnswer=true 일 때 정답 · 모범 해설 포함) */
export const getProblem = (problemId, includeAnswer = false) =>
  http.get(`/api/problems/${problemId}`, { params: { includeAnswer } })

/** 문제 선수 개념 트리 (구멍 지도, depth 0~3) */
export const getProblemConcepts = (problemId) => http.get(`/api/problems/${problemId}/concepts`)

/** 쌍둥이 & 징검다리 문제 추천 */
export const getProblemRecommend = (problemId) => http.get(`/api/problems/${problemId}/recommend`)
