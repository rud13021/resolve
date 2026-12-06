import axios from 'axios'

export const TOKEN_KEY = 'accessToken'

/**
 * 공통 axios 인스턴스 — 모든 API 호출은 이 인스턴스를 통해 Spring Boot(8080)로 보낸다.
 * - 요청: 저장된 accessToken 이 있으면 Authorization: Bearer <token> 자동 첨부
 * - 응답: 백엔드 공통 포맷 { success, data, message } 그대로 반환
 *         401 이면 토큰을 지우고 로그인 페이지로 이동
 */
const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 10000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => response.data,
  async (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem(TOKEN_KEY)
      // 순환 import 를 피하기 위해 router 는 필요할 때 불러온다.
      const { default: router } = await import('@/router')
      const current = router.currentRoute.value
      if (current.name !== 'login') {
        router.push({ name: 'login', query: { redirect: current.fullPath } })
      }
    }
    return Promise.reject(error)
  },
)

export default http
