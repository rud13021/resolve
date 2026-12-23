import { useRoute, useRouter } from 'vue-router'

// 로그인 화면에 채울 이메일을 담는 history.state 키. 이메일은 URL(쿼리)에 넣지 않는다.
const STATE_KEY = 'loginEmail'
// 로그인 화면 → 비밀번호 찾기 화면으로 넘기는 이메일의 history.state 키 (같은 이유로 쿼리에 넣지 않는다)
const PASSWORD_RESET_STATE_KEY = 'passwordResetEmail'

/**
 * 이메일을 채운 로그인 화면으로 보낸다. (가입 화면의 "이미 가입된 이메일" 안내, 탈퇴한 이메일 계정 안내, 비밀번호 재설정 완료 등)
 * - 다른 화면이면: 로그인 화면으로 이동하면서 이메일은 router state 로 넘긴다. 로그인 화면은 readLoginEmail() 로 읽는다.
 * - 이미 로그인 화면이면: 이동하지 않고 onSamePage(email) 를 불러 그 화면이 직접 채우게 한다.
 */
export function useLoginWithEmail() {
  const router = useRouter()
  const route = useRoute()

  /**
   * @param email 로그인 칸에 채울 이메일
   * @param options.redirect 로그인 뒤 돌아갈 경로 (safeRedirect 를 거친 값)
   * @param options.query 로그인 화면에 함께 넘길 쿼리 (예: { reset: 'done' }). 이메일 같은 개인정보는 넣지 않는다.
   * @param options.onSamePage 이미 로그인 화면일 때 부를 함수
   */
  function goToLoginWithEmail(email, { redirect = null, query = {}, onSamePage = null } = {}) {
    if (route.name === 'login' && onSamePage) {
      onSamePage(email)
      return
    }
    router.push({
      name: 'login',
      query: redirect ? { ...query, redirect } : query,
      state: { [STATE_KEY]: email },
    })
  }

  return { goToLoginWithEmail }
}

/** 로그인 화면에서: 다른 화면이 넘겨 준 이메일. 없으면 '' */
export function readLoginEmail() {
  return readStateString(STATE_KEY)
}

/** 비밀번호 찾기 화면으로 갈 때 라우트의 state. 이메일이 없으면 넘기지 않는다. */
export function passwordResetState(email) {
  return email ? { [PASSWORD_RESET_STATE_KEY]: email } : undefined
}

/** 비밀번호 찾기 화면에서: 로그인 화면이 넘겨 준 이메일. 없으면 '' */
export function readPasswordResetEmail() {
  return readStateString(PASSWORD_RESET_STATE_KEY)
}

function readStateString(key) {
  const value = window.history.state?.[key]
  return typeof value === 'string' ? value : ''
}
