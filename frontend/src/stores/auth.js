import { ref, computed } from 'vue'
import { defineStore } from 'pinia'
import { TOKEN_KEY } from '@/api/http'

/**
 * 인증 상태 (토큰 · 로그인 회원 요약).
 * 실제 로그인/로그아웃 API 호출은 Step 2(F1310) 구현 시 이 스토어에 추가한다.
 */
export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref(localStorage.getItem(TOKEN_KEY))
  const member = ref(null)

  const isLoggedIn = computed(() => !!accessToken.value)

  function setAuth(token, memberSummary = null) {
    accessToken.value = token
    member.value = memberSummary
    localStorage.setItem(TOKEN_KEY, token)
  }

  function clearAuth() {
    accessToken.value = null
    member.value = null
    localStorage.removeItem(TOKEN_KEY)
  }

  return { accessToken, member, isLoggedIn, setAuth, clearAuth }
})
