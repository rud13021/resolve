// accessToken 저장소 (localStorage). http.js 와 authStore 가 함께 사용한다.
const TOKEN_KEY = 'accessToken'

export const getToken = () => localStorage.getItem(TOKEN_KEY)
export const saveToken = (token) => localStorage.setItem(TOKEN_KEY, token)
export const removeToken = () => localStorage.removeItem(TOKEN_KEY)
