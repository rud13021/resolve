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
useAuthStore(pinia)
  .initialize()
  .finally(() => {
    app.use(router)
    app.mount('#app')
  })
