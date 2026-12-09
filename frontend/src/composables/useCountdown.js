import { onBeforeUnmount, ref } from 'vue'

/**
 * 초 단위 카운트다운 (인증번호 다시 받기 대기 시간 등).
 *   const timer = useCountdown(); timer.start(60) → timer.remaining 이 60 → 0 으로 줄어든다.
 */
export function useCountdown() {
  const remaining = ref(0)
  let handle = null

  function stop() {
    if (handle) clearInterval(handle)
    handle = null
    remaining.value = 0
  }

  function start(seconds) {
    stop()
    remaining.value = Math.max(0, Math.ceil(seconds))
    if (!remaining.value) return
    handle = setInterval(() => {
      remaining.value -= 1
      if (remaining.value <= 0) stop()
    }, 1000)
  }

  onBeforeUnmount(stop)

  return { remaining, start, stop }
}
