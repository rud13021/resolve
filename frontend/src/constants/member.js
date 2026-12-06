// 회원 학교급 · 학년 선택지 (백엔드 검증: 중학교 / 고등학교 / 대학교)
export const SCHOOL_LEVELS = ['중학교', '고등학교', '대학교']

export const GRADES_BY_SCHOOL = {
  중학교: ['1학년', '2학년', '3학년'],
  고등학교: ['1학년', '2학년', '3학년'],
  대학교: ['1학년', '2학년', '3학년', '4학년'],
}

// 탈퇴한 회원의 작성자 표시용 닉네임 — 가입 · 수정에서 사용할 수 없다.
// 변경 시 함께 수정할 위치: 백엔드 Member.WITHDRAWN_NICKNAME, BoardMapper.xml 의 sql "writerNickname"
export const RESERVED_NICKNAMES = ['탈퇴한 회원']

// 예약어 비교 전에 공백류(\s, \p{Z})와 보이지 않는 문자(U+200B~U+200D, U+FEFF)를 지운다. (백엔드 Member.isReservedNickname 과 같은 규칙)
const normalizeNickname = (nickname) => nickname.replace(/[\s\p{Z}\u200B-\u200D\uFEFF]/gu, '')

const RESERVED_NICKNAME_KEYS = RESERVED_NICKNAMES.map(normalizeNickname)

export const isReservedNickname = (nickname) =>
  RESERVED_NICKNAME_KEYS.includes(normalizeNickname(nickname))

/**
 * 새 비밀번호 검증 (백엔드 @NotBlank + @ValidPassword 와 같은 규칙). 문제가 없으면 '' 를 반환한다.
 * - 빈 입력은 "비밀번호를 입력해 주세요."
 * - 공백만으로 된 비밀번호 · 앞뒤 공백 거절
 * - 8~64자, UTF-8 기준 72바이트 이하 (BCrypt 제한: 한글 1자 = 3바이트)
 */
export function validateNewPassword(password) {
  if (password === '') return '비밀번호를 입력해 주세요.'
  if (password.trim() === '') return '비밀번호는 공백만으로 만들 수 없습니다.'
  if (password !== password.trim()) return '비밀번호 앞뒤에는 공백을 넣을 수 없습니다.'
  const length = [...password].length
  if (length < 8 || length > 64) return '비밀번호는 8~64자로 입력해 주세요.'
  if (new TextEncoder().encode(password).length > 72)
    return '비밀번호가 너무 깁니다. (한글은 1자에 3바이트, 최대 72바이트)'
  return ''
}
