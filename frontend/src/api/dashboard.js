import http from './http'

/** 입체 대시보드 통합 조회 (요약 · 영역 밸런스 · 취약 개념 TOP 5 · 최근 7일 추이) */
export const getDashboardOverview = () => http.get('/api/dashboard/overview')

/** 대시보드 요약 카드만 조회 */
export const getDashboardSummary = () => http.get('/api/dashboard/summary')
