/**
 * 로그인 · 가입 후 돌아갈 경로(redirect 쿼리)를 검증한다.
 * 앱 안의 경로만 허용한다: '/' 로 시작하고 '//' · '/\' 로 시작하지 않는 문자열.
 * ('//evil.com' 은 브라우저가 다른 사이트 주소로 해석한다)
 * @returns 안전한 경로. 허용되지 않으면 null
 */
export function safeRedirect(value) {
  if (typeof value !== 'string') return null
  if (!value.startsWith('/') || value.startsWith('//') || value.startsWith('/\\')) return null
  return value
}
