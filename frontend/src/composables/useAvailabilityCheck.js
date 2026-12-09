import { onScopeDispose, ref } from 'vue'

/**
 * 이메일 · 닉네임 중복 확인 상태 관리.
 * - schedule(value): 입력이 멈추면(delay ms) 확인한다. (debounce)
 * - run(value): 바로 확인한다. (blur · 제출 직전)
 * - 늦게 도착한 이전 응답은 버린다.
 *
 * status: 'idle' | 'checking' | 'available' | 'taken' | 'failed'(네트워크 오류 등으로 확인 못 함)
 * @param request (value) => Promise<{ data: { available } }>
 */
export function useAvailabilityCheck(request, { delay = 500 } = {}) {
  const status = ref('idle')
  let checkedValue = null
  let timer = null
  let sequence = 0

  function cancelPending() {
    clearTimeout(timer)
    timer = null
    sequence += 1
  }

  function reset() {
    cancelPending()
    checkedValue = null
    status.value = 'idle'
  }

  async function run(value) {
    // 같은 값을 이미 확인했으면 다시 묻지 않는다.
    if (value === checkedValue && (status.value === 'available' || status.value === 'taken')) {
      clearTimeout(timer)
      return status.value
    }
    cancelPending()
    const current = sequence
    status.value = 'checking'
    try {
      const { data } = await request(value)
      if (current !== sequence) return status.value
      checkedValue = value
      status.value = data.available ? 'available' : 'taken'
    } catch {
      if (current !== sequence) return status.value
      checkedValue = null
      status.value = 'failed'
    }
    return status.value
  }

  function schedule(value) {
    if (value === checkedValue && (status.value === 'available' || status.value === 'taken')) return
    cancelPending()
    checkedValue = null
    status.value = 'idle'
    timer = setTimeout(() => run(value), delay)
  }

  onScopeDispose(cancelPending)

  return { status, schedule, run, reset }
}
