import http from './http'

/** 내 오답노트 목록 (resolved, wrongReason, category, page, size) */
export const getWrongNotes = (params) => http.get('/api/wrong-notes', { params })

/** 오답 클리닉 처방전 상세 (오답 정보 + 선수 개념 트리 + 징검다리 + 쌍둥이 문제) */
export const getWrongNoteDetail = (detailId) => http.get(`/api/wrong-notes/${detailId}`)

/** 오답 원인 태그 · 메모 · 극복 여부 수정 */
export const updateWrongNote = (detailId, payload) =>
  http.patch(`/api/wrong-notes/${detailId}`, payload)

/** 오답노트에서 제외 */
export const deleteWrongNote = (detailId) => http.delete(`/api/wrong-notes/${detailId}`)

/** 쌍둥이 문제 극복 졸업 인증 */
export const verifyWrongNote = (detailId, payload) =>
  http.post(`/api/wrong-notes/${detailId}/verify`, payload)
