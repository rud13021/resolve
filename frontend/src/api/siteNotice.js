import http from './http'

/** 지금 노출 중인 서비스 공지 배너 (로그인 없이, 최대 3개) → [{ noticeId, message, level, startsAt, endsAt }] */
export const getSiteNotices = () => http.get('/api/site-notice')
