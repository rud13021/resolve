// 회원 학교급 · 학년 선택지 (백엔드 검증: 중학교 / 고등학교 / 대학교)
export const SCHOOL_LEVELS = ['중학교', '고등학교', '대학교']

// 재학생이 아닌 경우(졸업 · 휴학 · 검정고시 등)를 위한 학년 선택지. 백엔드는 grade 를 30자 이하 문자열로 받는다.
export const GRADE_ETC = '졸업/기타'

export const GRADES_BY_SCHOOL = {
  중학교: ['1학년', '2학년', '3학년', GRADE_ETC],
  고등학교: ['1학년', '2학년', '3학년', GRADE_ETC],
  대학교: ['1학년', '2학년', '3학년', '4학년', GRADE_ETC],
}

// 입력 길이 제한 (백엔드 SignupRequest · MemberUpdateRequest 의 @Size 와 같은 값)
export const EMAIL_MAX_LENGTH = 100
export const LOGIN_ID_MAX_LENGTH = 20
export const NAME_MAX_LENGTH = 50
export const NICKNAME_MIN_LENGTH = 2
export const NICKNAME_MAX_LENGTH = 20
export const PASSWORD_MIN_LENGTH = 8
export const PASSWORD_MAX_LENGTH = 64

// 백엔드 AuthService.EMAIL_PATTERN 과 같은 규칙
export const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/* ───── 필드별 검증 (백엔드와 같은 규칙 · 같은 메시지). 문제가 없으면 '' 를 반환한다. ───── */

export function validateEmail(email) {
  const value = email.trim()
  if (!value) return '이메일을 입력해 주세요.'
  if (value.length > EMAIL_MAX_LENGTH) return '이메일은 100자 이하로 입력해 주세요.'
  if (!EMAIL_PATTERN.test(value)) return '이메일 형식이 올바르지 않습니다.'
  return ''
}

// 아이디 규칙 (백엔드 Member.LOGIN_ID_REGEX 와 같은 규칙): 영문 소문자로 시작, 영문 소문자 · 숫자 · 밑줄, 4~20자
export const LOGIN_ID_PATTERN = /^[a-z][a-z0-9_]{3,19}$/

export function validateLoginId(loginId) {
  const value = loginId.trim()
  if (!value) return '아이디를 입력해 주세요.'
  if (!LOGIN_ID_PATTERN.test(value))
    return '아이디는 영문 소문자로 시작하는 4~20자의 영문 소문자 · 숫자 · 밑줄(_)로 입력해 주세요.'
  return ''
}

// 이메일 인증번호 (백엔드 RestoreRequest.CODE_REGEX 와 같은 규칙): 숫자 6자리
export const EMAIL_CODE_LENGTH = 6
export const EMAIL_CODE_PATTERN = /^\d{6}$/

export function validateEmailCode(code) {
  if (!code) return '인증번호를 입력해 주세요.'
  if (!EMAIL_CODE_PATTERN.test(code)) return '인증번호 6자리 숫자를 입력해 주세요.'
  return ''
}

export function validateName(name) {
  const value = name.trim()
  if (!value) return '이름을 입력해 주세요.'
  if (value.length > NAME_MAX_LENGTH) return '이름은 50자 이하로 입력해 주세요.'
  return ''
}

export function validateNickname(nickname) {
  const value = nickname.trim()
  if (!value) return '닉네임을 입력해 주세요.'
  if (value.length < NICKNAME_MIN_LENGTH || value.length > NICKNAME_MAX_LENGTH)
    return '닉네임은 2~20자로 입력해 주세요.'
  if (isReservedNickname(value)) return '사용할 수 없는 닉네임입니다.'
  return ''
}

export function validateDailyGoalCount(count) {
  const goal = Number(count)
  if (count === '' || count === null || !Number.isInteger(goal) || goal < 1 || goal > 100)
    return '하루 목표 문항 수는 1~100 사이의 숫자로 입력해 주세요.'
  return ''
}

// 가입 화면에서 이미 가입된 이메일을 입력했을 때의 안내. 탈퇴 여부는 개인정보라 활성 · 탈퇴 계정 모두 같은 문구를 쓴다.
export const EMAIL_TAKEN_NOTICE =
  '이미 가입된 이메일이에요. 본인 계정이라면 로그인해 주세요. 탈퇴한 계정도 로그인하면 복구할 수 있어요.'

// 탈퇴한 회원의 작성자 표시용 닉네임 — 가입 · 수정에서 사용할 수 없다.
// 변경 시 함께 수정할 위치: 백엔드 Member.WITHDRAWN_NICKNAME, BoardMapper.xml 의 sql "writerNickname"
export const RESERVED_NICKNAMES = ['탈퇴한 회원']

// 예약어 비교 전에 공백류(\s, \p{Z})와 보이지 않는 문자(U+200B~U+200D, U+FEFF)를 지운다. (백엔드 Member.isReservedNickname 과 같은 규칙)
const normalizeNickname = (nickname) => nickname.replace(/[\s\p{Z}\u200B-\u200D\uFEFF]/gu, '')

const RESERVED_NICKNAME_KEYS = RESERVED_NICKNAMES.map(normalizeNickname)

export function isReservedNickname(nickname) {
  return RESERVED_NICKNAME_KEYS.includes(normalizeNickname(nickname))
}

/**
 * 새 비밀번호 검증 (백엔드 @NotBlank + @ValidPassword 와 같은 규칙). 문제가 없으면 '' 를 반환한다.
 * - 빈 입력은 "비밀번호를 입력해 주세요."
 * - 공백만으로 된 비밀번호 · 앞뒤 공백 거절
 * - 8~64자, UTF-8 기준 72바이트 이하 (BCrypt 제한: 한글 1자 = 3바이트, 이모지 4바이트)
 */
export function validateNewPassword(password) {
  if (password === '') return '비밀번호를 입력해 주세요.'
  if (password.trim() === '') return '비밀번호는 공백만으로 만들 수 없습니다.'
  if (password !== password.trim()) return '비밀번호 앞뒤에는 공백을 넣을 수 없습니다.'
  const length = [...password].length
  if (length < PASSWORD_MIN_LENGTH || length > PASSWORD_MAX_LENGTH)
    return '비밀번호는 8~64자로 입력해 주세요.'
  if (new TextEncoder().encode(password).length > 72)
    return '비밀번호가 너무 깁니다. 한글·이모지를 줄이거나 더 짧게 입력해 주세요.'
  return ''
}

/**
 * 화면에 항상 보여 주는 비밀번호 규칙과 충족 여부.
 * state: 'idle'(아직 입력 전) | 'met' | 'unmet'
 */
export function passwordRuleStates(password) {
  const length = [...password].length
  const state = (met) => (password === '' ? 'idle' : met ? 'met' : 'unmet')
  return [
    {
      key: 'length',
      label: '8~64자',
      state: state(length >= PASSWORD_MIN_LENGTH && length <= PASSWORD_MAX_LENGTH),
    },
    { key: 'trim', label: '앞뒤 공백 없음', state: state(password === password.trim()) },
  ]
}
