import http from './http'

/** F1306 회원가입 */
export const signup = (payload) => http.post('/api/auth/signup', payload)

/** F1310 로그인 → { accessToken, tokenType, expiresIn, member } */
export const login = (email, password) => http.post('/api/auth/login', { email, password })

/** F1310 로그아웃 */
export const logout = () => http.post('/api/auth/logout')
