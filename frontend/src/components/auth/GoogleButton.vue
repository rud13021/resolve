<script setup>
import { onMounted, ref } from 'vue'

/**
 * Google 공식 로그인 버튼 (Google Identity Services).
 * 사용자가 계정을 고르면 ID 토큰을 credential 이벤트로 올려 준다. → 백엔드 POST /api/auth/google 로 보낸다.
 * VITE_GOOGLE_CLIENT_ID 가 비어 있으면 아무것도 그리지 않는다.
 */
const props = defineProps({
  /** 버튼 문구: 'signin_with'(Google 계정으로 로그인) | 'signup_with'(Google 계정으로 가입하기) | 'continue_with' */
  text: { type: String, default: 'signin_with' },
  /** 버튼 아래 구분선에 넣을 문구 (예: '또는 이메일로 가입') */
  dividerText: { type: String, default: '또는' },
  /** 구분선 위치: 'below'(버튼 아래 — 버튼이 폼 위에 있을 때) | 'above'(버튼 위 — 버튼이 폼 아래에 있을 때) */
  dividerPosition: { type: String, default: 'below' },
})
const emit = defineEmits(['credential'])

const GSI_SCRIPT_URL = 'https://accounts.google.com/gsi/client'
const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID

const container = ref(null)
const loadFailed = ref(false)

function loadScript() {
  if (window.google?.accounts?.id) return Promise.resolve()
  // 로그인 · 가입 화면을 오가도 스크립트는 한 번만 불러온다.
  window.__gsiScriptPromise ??= new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = GSI_SCRIPT_URL
    script.async = true
    script.onload = resolve
    script.onerror = () => {
      window.__gsiScriptPromise = null
      script.remove()
      reject(new Error('Google 스크립트를 불러오지 못했습니다.'))
    }
    document.head.appendChild(script)
  })
  return window.__gsiScriptPromise
}

onMounted(async () => {
  if (!clientId) return
  try {
    await loadScript()
    if (!container.value) return
    window.google.accounts.id.initialize({
      client_id: clientId,
      callback: (response) => emit('credential', response.credential),
    })
    window.google.accounts.id.renderButton(container.value, {
      type: 'standard',
      theme: 'outline',
      size: 'large',
      shape: 'rectangular',
      logo_alignment: 'center',
      text: props.text,
      locale: 'ko',
      width: Math.min(400, container.value.offsetWidth),
    })
  } catch {
    loadFailed.value = true
  }
})
</script>

<template>
  <div v-if="clientId" class="google" :class="{ 'divider-above': dividerPosition === 'above' }">
    <div ref="container" class="google-button"></div>
    <p v-if="loadFailed" class="load-failed" role="status">
      Google 로그인을 불러오지 못했어요. 네트워크나 광고 차단 설정을 확인해 주세요.
    </p>
    <div class="divider" role="separator">
      <span>{{ dividerText }}</span>
    </div>
  </div>
</template>

<style scoped>
.google {
  display: flex;
  flex-direction: column;
  gap: 16px;
  margin-bottom: 16px;
}

/* 폼 아래에 놓일 때: 구분선을 버튼 위로 올리고, 여백도 위쪽(폼과의 사이)에 둔다. */
.google.divider-above {
  flex-direction: column-reverse;
  margin: 16px 0 0;
}

.google-button {
  display: flex;
  justify-content: center;
  /* Google 버튼이 그려지기 전에도 자리를 잡아 두어 화면이 밀리지 않게 한다. */
  min-height: 44px;
}

.load-failed {
  margin: 0;
  font-size: 13px;
  text-align: center;
  color: var(--color-text-sub);
}

.divider {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.divider::before,
.divider::after {
  content: '';
  flex: 1;
  height: 1px;
  background: var(--color-border);
}
</style>
