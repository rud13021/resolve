/**
 * 서버 날짜(LocalDateTime, 예: 2026-12-06T17:12:13)를 화면용 문자열로 바꾼다.
 * - 1분 미만: 방금 전 / 1시간 미만: N분 전 / 24시간 미만: N시간 전 / 그 이후: 2026.12.06
 */
export function formatRelative(value) {
  if (!value) return ''
  const date = new Date(value)
  const diffSec = Math.floor((Date.now() - date.getTime()) / 1000)
  if (diffSec < 60) return '방금 전'
  if (diffSec < 3600) return `${Math.floor(diffSec / 60)}분 전`
  if (diffSec < 86400) return `${Math.floor(diffSec / 3600)}시간 전`
  return formatDate(value)
}

/** 2026.12.06 */
export function formatDate(value) {
  if (!value) return ''
  const d = new Date(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}.${pad(d.getMonth() + 1)}.${pad(d.getDate())}`
}

/** 2026.12.06 17:12 */
export function formatDateTime(value) {
  if (!value) return ''
  const d = new Date(value)
  const pad = (n) => String(n).padStart(2, '0')
  return `${formatDate(value)} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}
