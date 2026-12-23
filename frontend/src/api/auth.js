import http from './http'

/** 이메일 중복 확인 → { available } */
export const checkEmail = (email) => http.get('/api/auth/check-email', { params: { email } })

/** 아이디 중복 확인 → { available } */
export const checkLoginId = (loginId) =>
  http.get('/api/auth/check-login-id', { params: { loginId } })

/** 닉네임 중복 확인 → { available } (예약어는 false, 로그인 상태면 내 현재 닉네임은 true) */
export const checkNickname = (nickname) =>
  http.get('/api/auth/check-nickname', { params: { nickname } })

/** 회원가입 인증번호 받기 → { email, expiresIn, resendIn } (1분 안에 다시 요청하면 429, 이미 가입한 이메일이면 409) */
export const sendSignupCode = (email) => http.post('/api/auth/email/send-code', { email })

/** 회원가입 인증번호 확인 (틀리면 400, data.field = 'code') */
export const verifySignupCode = (email, code) =>
  http.post('/api/auth/email/verify-code', { email, code })

/** F1306 회원가입 (이메일 인증을 마친 이메일만) */
export const signup = (payload) => http.post('/api/auth/signup', payload)

/**
 * F1310 로그인 (identifier: 이메일 또는 아이디) → { accessToken, tokenType, expiresIn, member }
 * 탈퇴한 계정이면 403 (복구할지 물어본 뒤 sendRestoreCode → restore)
 */
export const login = (identifier, password) =>
  http.post('/api/auth/login', { identifier, password })

/** 탈퇴한 이메일 · 비밀번호 계정 복구 인증번호 받기 → { email(가려진 주소), expiresIn, resendIn } */
export const sendRestoreCode = (identifier, password) =>
  http.post('/api/auth/restore/send-code', { identifier, password })

/** 탈퇴한 이메일 · 비밀번호 계정 복구 → 로그인과 같은 응답 { accessToken, …, member } */
export const restore = (identifier, password, code) =>
  http.post('/api/auth/restore', { identifier, password, code })

/**
 * 비밀번호 찾기 인증번호 받기 → { email, expiresIn, resendIn }
 * (1분 안에 다시 요청하면 429, 가입하지 않은 이메일이면 404 · Google 가입 계정이면 400 — 둘 다 data.field = 'email')
 */
export const sendPasswordResetCode = (email) =>
  http.post('/api/auth/password-reset/send-code', { email })

/** 비밀번호 찾기 인증번호 확인 (틀리면 400, data.field = 'code') */
export const verifyPasswordResetCode = (email, code) =>
  http.post('/api/auth/password-reset/verify-code', { email, code })

/**
 * 비밀번호 재설정 (code 는 verifyPasswordResetCode 로 확인한 번호)
 * 확인하지 않았거나 확인 후 10분이 지났으면 400 EMAIL_NOT_VERIFIED (data.field = 'code')
 */
export const resetPassword = (email, code, newPassword) =>
  http.post('/api/auth/password-reset', { email, code, newPassword })

/**
 * Google 로그인. idToken 은 Google 버튼이 돌려준 credential.
 * → 가입한 계정: { registered: true, login: { accessToken, …, member } }
 * → 처음 온 계정: { registered: false, profile: { email, name } } (추가 정보를 받아 googleSignup 호출)
 * → 탈퇴한 계정: { registered: false, withdrawn: true, profile } (복구 모달에서 sendGoogleRestoreCode → googleRestore)
 */
export const googleLogin = (idToken) => http.post('/api/auth/google', { idToken })

/** Google 계정으로 회원가입 → 로그인과 같은 응답 { accessToken, …, member } */
export const googleSignup = (payload) => http.post('/api/auth/google/signup', payload)

/** 탈퇴한 Google 계정 복구 인증번호 받기 → { email(가려진 주소), expiresIn, resendIn } */
export const sendGoogleRestoreCode = (idToken) =>
  http.post('/api/auth/google/restore/send-code', { idToken })

/** 탈퇴한 Google 계정 복구 (메일로 받은 인증번호와 함께) → 로그인과 같은 응답 { accessToken, …, member } */
export const googleRestore = (idToken, code) =>
  http.post('/api/auth/google/restore', { idToken, code })

/** F1310 로그아웃 */
export const logout = () => http.post('/api/auth/logout')
