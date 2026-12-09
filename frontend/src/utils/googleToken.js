/**
 * Google ID 토큰(JWT)의 본문에서 이메일을 꺼낸다. 화면에 채워 보여 주는 용도로만 쓴다.
 * (토큰의 진위는 백엔드가 검증한다. 여기서는 서명을 확인하지 않는다)
 * @returns 이메일. 읽을 수 없으면 ''
 */
export function readGoogleEmail(idToken) {
  try {
    const payload = idToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    const json = decodeURIComponent(
      atob(payload.padEnd(payload.length + ((4 - (payload.length % 4)) % 4), '='))
        .split('')
        .map((char) => `%${char.charCodeAt(0).toString(16).padStart(2, '0')}`)
        .join(''),
    )
    const email = JSON.parse(json).email
    return typeof email === 'string' ? email : ''
  } catch {
    return ''
  }
}
