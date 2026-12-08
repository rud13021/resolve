import http from './http'

/** 영역별 개념 트레일 목록 (내 정복률 · 추천 여부 · 다음 도전 개념 포함) */
export const getTrails = (school) =>
  http.get('/api/trails', { params: school ? { school } : undefined })

/** 특정 영역 개념 트레일 로드맵 상세 (슬래시 포함 영역명 안전 처리) */
export const getTrailDetail = (category, school) =>
  http.get('/api/trails/detail', {
    params: school ? { category, school } : { category },
  })

/** 트레일 개념 노드 상세 & 단계별 연습 문제 (하 → 중 → 상) */
export const getTrailNodeDetail = (conceptId, school) =>
  http.get(`/api/trails/nodes/${conceptId}`, {
    params: school ? { school } : undefined,
  })
