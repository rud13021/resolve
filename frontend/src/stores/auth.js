import { ref, computed } from 'vue'
import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import * as memberApi from '@/api/member'
import { getToken, saveToken, removeToken } from '@/utils/token'

/**
 * 인증 상태 (accessToken · 로그인 회원 정보)
 * - 앱 시작 시 initialize() 로 토큰이 유효한지 확인하고 회원 정보를 다시 받아온다.
 */
export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref(getToken())
  const member = ref(null)
  // 로그인돼 있다가 토큰 만료(401)로 풀렸는지. 로그인 화면이 "만료됐어요" 와 "로그인이 필요해요" 를 구분해 안내한다.
  const sessionExpired = ref(false)
  // Google 계정을 골랐지만 아직 가입하지 않은 상태: { idToken, email, name }
  // 가입 화면이 이 값을 보고 "추가 정보만 입력" 모드로 바뀐다. 새로고침하면 사라진다(다시 Google 버튼을 누르면 됨).
  const pendingGoogle = ref(null)

  const isLoggedIn = computed(() => !!accessToken.value)
  const memberId = computed(() => member.value?.memberId ?? null)
  // 관리자 버튼 · 메뉴를 보여 줄지 판단할 때만 쓴다. 실제 권한은 서버(토큰의 역할)가 확인한다.
  const isAdmin = computed(() => member.value?.role === 'ROLE_ADMIN')

  function setAuth(token, memberInfo) {
    accessToken.value = token
    member.value = memberInfo
    sessionExpired.value = false
    saveToken(token)
  }

  function clearAuth() {
    accessToken.value = null
    member.value = null
    removeToken()
  }

  /** 401 응답으로 로그인이 풀렸을 때 (http.js 인터셉터가 호출) */
  function expireSession() {
    clearAuth()
    sessionExpired.value = true
  }

  async function login(identifier, password) {
    const { data } = await authApi.login(identifier, password)
    setAuth(data.accessToken, data.member)
    return data.member
  }

  /** 탈퇴한 이메일 · 비밀번호 계정을 복구하고 로그인한다. (로그인이 403 으로 답했을 때, 메일로 받은 인증번호와 함께) */
  async function restore(identifier, password, code) {
    const { data } = await authApi.restore(identifier, password, code)
    setAuth(data.accessToken, data.member)
    return data.member
  }

  /**
   * Google 버튼이 돌려준 ID 토큰으로 로그인한다.
   * @returns 'registered' 가입한 계정 (로그인 완료)
   *          'new'        처음 온 계정 (pendingGoogle 에 프로필 저장 → 가입 화면으로)
   *          'withdrawn'  탈퇴한 계정 (로그인되지 않음 → 복구 모달에서 인증번호를 받아 restoreWithGoogle)
   */
  async function loginWithGoogle(idToken) {
    const { data } = await authApi.googleLogin(idToken)
    if (data.registered) {
      pendingGoogle.value = null
      setAuth(data.login.accessToken, data.login.member)
      return 'registered'
    }
    if (data.withdrawn) {
      pendingGoogle.value = null
      return 'withdrawn'
    }
    pendingGoogle.value = { idToken, email: data.profile.email, name: data.profile.name }
    return 'new'
  }

  /** 탈퇴한 Google 계정을 복구하고 로그인한다. (메일로 받은 인증번호와 함께) */
  async function restoreWithGoogle(idToken, code) {
    const { data } = await authApi.googleRestore(idToken, code)
    setAuth(data.accessToken, data.member)
    return data.member
  }

  /** Google 계정으로 가입하고 바로 로그인한다. profile: { name, nickname, schoolLevel, … , termsAgreed } */
  async function signupWithGoogle(profile) {
    const { data } = await authApi.googleSignup({
      idToken: pendingGoogle.value.idToken,
      ...profile,
    })
    pendingGoogle.value = null
    setAuth(data.accessToken, data.member)
    return data.member
  }

  function cancelGoogleSignup() {
    pendingGoogle.value = null
  }

  /** 서버 로그아웃 호출이 실패해도(토큰 만료 등) 클라이언트 상태는 항상 비운다. */
  async function logout() {
    try {
      if (accessToken.value) {
        await authApi.logout()
      }
    } catch {
      // 무시: 서버는 토큰을 저장하지 않으므로 클라이언트 토큰 폐기만으로 로그아웃된다.
    } finally {
      clearAuth()
    }
  }

  async function fetchMe() {
    const { data } = await memberApi.getMe()
    member.value = data
    return data
  }

  /**
   * 저장된 토큰이 있으면 회원 정보를 복원한다.
   * 토큰이 무효(401) · 정지(403)면 http.js 인터셉터가 이미 로그인 상태를 지운다.
   * 서버 오류(5xx) · 네트워크 오류는 토큰이 무효라는 뜻이 아니므로 토큰을 남기고 다음 이동 때 다시 시도한다.
   */
  async function initialize() {
    if (!accessToken.value) return
    try {
      await fetchMe()
    } catch (error) {
      const status = error?.response?.status
      if (status && status < 500) clearAuth()
    }
  }

  return {
    accessToken,
    member,
    sessionExpired,
    pendingGoogle,
    isLoggedIn,
    memberId,
    isAdmin,
    setAuth,
    clearAuth,
    expireSession,
    login,
    restore,
    loginWithGoogle,
    restoreWithGoogle,
    signupWithGoogle,
    cancelGoogleSignup,
    logout,
    fetchMe,
    initialize,
  }
})
