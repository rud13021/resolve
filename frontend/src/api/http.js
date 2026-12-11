import axios from 'axios'
import { getToken } from '@/utils/token'

/**
 * 공통 axios 인스턴스 — 모든 API 호출은 이 인스턴스를 통해 Spring Boot(8080)로 보낸다.
 * - 개발 환경(vite dev): 빈 baseURL('')로 보내 Vite 프록시(/api -> localhost:8080)를 타므로
 *   PC(localhost:5173)와 모바일(192.168.x.x:5173) 모두 CORS·방화벽 없이 정상 동작한다.
 * - 요청: 저장된 accessToken 이 있으면 Authorization: Bearer <token> 자동 첨부
 * - 응답: 백엔드 공통 포맷 { success, data, message } 를 그대로 반환
 * - 401: 로그인 상태를 지우고 로그인 페이지로 이동 (로그인 · Google 로그인 등 /api/auth/ 요청의 401 은 제외)
 *        로그인돼 있다가 401 을 받은 경우 reason=expired 를 붙여 만료 안내를 보여 준다.
 * - 403 SUSPENDED_ACCOUNT: 로그인한 채로 관리자에게 정지됐다는 뜻이다. 로그인 상태를 지우고
 *        로그인 페이지로 보내 reason=suspended 로 정지 안내를 보여 준다. (/api/auth/ 요청은 화면이 직접 안내한다)
 */
const baseURL = import.meta.env.DEV ? '' : import.meta.env.VITE_API_BASE_URL || ''

const http = axios.create({
  baseURL,
  timeout: 10000,
})

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => response.data,
  async (error) => {
    // /api/auth/ 의 401 은 "로그인에 실패했다" 는 뜻이지 세션이 만료된 것이 아니므로, 화면이 직접 안내한다.
    const isAuthRequest = error.config?.url?.includes('/api/auth/')
    const isSuspended =
      error.response?.status === 403 && error.response?.data?.data?.code === 'SUSPENDED_ACCOUNT'
    if (isSuspended && !isAuthRequest) {
      const [{ useAuthStore }, { default: router }] = await Promise.all([
        import('@/stores/auth'),
        import('@/router'),
      ])
      const auth = useAuthStore()
      if (auth.isLoggedIn) {
        auth.clearAuth()
        router.push({ name: 'login', query: { reason: 'suspended' } })
      }
    }
    if (error.response?.status === 401 && !isAuthRequest) {
      // 순환 import 를 피하기 위해 store · router 는 필요할 때 불러온다.
      const [{ useAuthStore }, { default: router }] = await Promise.all([
        import('@/stores/auth'),
        import('@/router'),
      ])
      const auth = useAuthStore()
      const wasLoggedIn = auth.isLoggedIn
      if (wasLoggedIn) auth.expireSession()
      else auth.clearAuth()

      const current = router.currentRoute.value
      if (current.meta.requiresAuth) {
        router.push({
          name: 'login',
          query: { redirect: current.fullPath, reason: wasLoggedIn ? 'expired' : 'required' },
        })
      }
    }
    return Promise.reject(error)
  },
)

export default http
