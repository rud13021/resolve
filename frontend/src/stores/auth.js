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

  const isLoggedIn = computed(() => !!accessToken.value)
  const memberId = computed(() => member.value?.memberId ?? null)

  function setAuth(token, memberInfo) {
    accessToken.value = token
    member.value = memberInfo
    saveToken(token)
  }

  function clearAuth() {
    accessToken.value = null
    member.value = null
    removeToken()
  }

  async function login(email, password) {
    const { data } = await authApi.login(email, password)
    setAuth(data.accessToken, data.member)
    return data.member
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

  /** 새로고침 후 저장된 토큰이 있으면 회원 정보를 복원하고, 유효하지 않으면 로그아웃 상태로 만든다. */
  async function initialize() {
    if (!accessToken.value) return
    try {
      await fetchMe()
    } catch {
      clearAuth()
    }
  }

  return {
    accessToken,
    member,
    isLoggedIn,
    memberId,
    setAuth,
    clearAuth,
    login,
    logout,
    fetchMe,
    initialize,
  }
})
