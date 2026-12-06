// 회원 학교급 · 학년 선택지 (백엔드 검증: 중학교 / 고등학교 / 대학교)
export const SCHOOL_LEVELS = ['중학교', '고등학교', '대학교']

export const GRADES_BY_SCHOOL = {
  중학교: ['1학년', '2학년', '3학년'],
  고등학교: ['1학년', '2학년', '3학년'],
  대학교: ['1학년', '2학년', '3학년', '4학년'],
}

// 탈퇴한 회원의 작성자 표시용 닉네임 (백엔드 Member.WITHDRAWN_NICKNAME 과 동일) — 가입 · 수정에서 사용할 수 없다.
export const RESERVED_NICKNAMES = ['탈퇴한 회원']

export const isReservedNickname = (nickname) => RESERVED_NICKNAMES.includes(nickname.trim())

/**
 * 새 비밀번호 검증 (백엔드 @ValidPassword 와 같은 규칙). 문제가 없으면 '' 를 반환한다.
 * - 공백만으로 된 비밀번호 · 앞뒤 공백 거절
 * - 8~64자, UTF-8 기준 72바이트 이하 (BCrypt 제한: 한글 1자 = 3바이트)
 */
export function validateNewPassword(password) {
  if (password.trim() === '') return '비밀번호는 공백만으로 만들 수 없습니다.'
  if (password !== password.trim()) return '비밀번호 앞뒤에는 공백을 넣을 수 없습니다.'
  const length = [...password].length
  if (length < 8 || length > 64) return '비밀번호는 8~64자로 입력해 주세요.'
  if (new TextEncoder().encode(password).length > 72)
    return '비밀번호가 너무 깁니다. (한글은 1자에 3바이트, 최대 72바이트)'
  return ''
}
