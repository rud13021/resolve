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
