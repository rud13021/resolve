import './assets/main.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)

// 저장된 토큰으로 로그인 상태를 먼저 복원한 뒤 라우터를 시작한다. (라우터 가드가 올바른 상태를 보도록)
// 첫 이동이 끝난 뒤 마운트해, /admin 으로 바로 들어와도 일반 헤더가 잠깐 보였다 바뀌지 않게 한다.
useAuthStore(pinia)
  .initialize()
  .finally(() => {
    app.use(router)
    router.isReady().finally(() => app.mount('#app'))
  })
