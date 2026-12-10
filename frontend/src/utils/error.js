/**
 * axios 오류에서 사용자에게 보여줄 메시지를 꺼낸다.
 * 백엔드 공통 포맷 { success: false, data: null, message } 의 message 를 우선 사용한다.
 */
export function getErrorMessage(
  error,
  fallback = '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.',
) {
  if (error?.response?.data?.message) {
    return error.response.data.message
  }
  if (error?.code === 'ECONNABORTED') {
    return '서버 응답이 늦어지고 있어요. 잠시 후 다시 시도해 주세요.'
  }
  if (!error?.response) {
    return '서버에 연결할 수 없어요. 네트워크 상태를 확인해 주세요.'
  }
  return fallback
}

/**
 * 서버 오류가 어느 입력 필드에 대한 것인지 꺼낸다.
 * 백엔드는 특정 필드의 오류(검증 실패 · 중복 등)일 때 { success: false, data: { field }, message } 로 응답한다.
 * @returns 요청 필드 이름 (예: 'email', 'newPassword'). 특정 필드의 오류가 아니면 null
 */
export function getErrorField(error) {
  return error?.response?.data?.data?.field ?? null
}

/**
 * 같은 상태 코드의 오류를 구분해야 할 때 백엔드가 내려 주는 오류 코드 이름. { data: { code } }
 * (백엔드 ErrorCode 중 codeExposed 인 것만 내려온다)
 * @returns 오류 코드 이름 (예: 'WITHDRAWN_PASSWORD_ACCOUNT'). 없으면 null
 */
export function getErrorCode(error) {
  return error?.response?.data?.data?.code ?? null
}

/** Google 로 들어왔는데 같은 이메일의 탈퇴한 이메일 · 비밀번호 계정이 있음 (409) */
export function isWithdrawnPasswordAccountError(error) {
  return error?.response?.status === 409 && getErrorCode(error) === 'WITHDRAWN_PASSWORD_ACCOUNT'
}

/**
 * 관리자 API 오류 메시지. 403 은 대부분 "토큰에 관리자 권한이 없음"(DB 에서 역할만 바꾸고 다시 로그인하지 않음)이라
 * 다시 로그인하라고 안내한다. 정지된 계정의 403(SUSPENDED_ACCOUNT)은 서버 메시지를 그대로 보여 준다.
 */
export function getAdminErrorMessage(error, fallback) {
  if (error?.response?.status === 403 && getErrorCode(error) !== 'SUSPENDED_ACCOUNT') {
    return '관리자 권한이 확인되지 않았어요. 다시 로그인해 주세요.'
  }
  return getErrorMessage(error, fallback)
}
