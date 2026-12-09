import { computed, reactive, watch } from 'vue'

/**
 * 필드별 검증 상태 관리.
 * - blur(name): 포커스가 빠질 때 호출 → 그 필드를 검사한다. 한 번 검사한 필드는 입력할 때마다 다시 검사한다.
 *   아직 비어 있는 칸은 검사하지 않는다. (지나가기만 해도 "입력해 주세요" 가 뜨면서 화면이 밀리는 것을 막는다.
 *   빈 필수 칸은 제출할 때 validateAll() 이 잡는다)
 * - touch(name): 값이 비어 있어도 바로 검사한다.
 * - validateAll(): 제출할 때 모든 필드를 검사한다.
 * - setServerError(name, message): 서버가 돌려준 오류를 해당 필드에 표시한다. 그 필드를 고치면 지워진다.
 *   이 폼에 없는 필드면 false 를 반환한다. (호출한 쪽에서 폼 전체 오류로 표시)
 *
 * @param form 입력값을 담은 reactive 객체
 * @param validators { 필드 이름: () => 오류 메시지 또는 '' } — 선언한 순서가 "첫 번째 오류 필드"를 정한다.
 */
export function useFormValidation(form, validators) {
  const names = Object.keys(validators)
  const touched = reactive({})
  const localErrors = reactive({})
  const serverErrors = reactive({})

  names.forEach((name) => {
    watch(
      () => validators[name](),
      (message) => {
        if (touched[name]) localErrors[name] = message
      },
    )
    if (name in form) {
      watch(
        () => form[name],
        () => {
          serverErrors[name] = ''
        },
      )
    }
  })

  /** { 필드 이름: 표시할 오류 메시지 } */
  const errors = computed(() =>
    Object.fromEntries(names.map((name) => [name, localErrors[name] || serverErrors[name] || ''])),
  )

  /** @returns 그 필드가 유효하면 true */
  function touch(name) {
    touched[name] = true
    localErrors[name] = validators[name]()
    return !localErrors[name]
  }

  /** @returns 검사했고 유효하면 true. 비어 있어서 검사하지 않았으면 false */
  function blur(name) {
    const value = form[name]
    if (value === '' || value === null || value === undefined) return false
    return touch(name)
  }

  /** @returns 모든 필드가 유효하면 true */
  function validateAll() {
    return names.map(touch).every(Boolean)
  }

  /** @returns 이 폼의 필드라서 표시했으면 true */
  function setServerError(name, message) {
    if (!names.includes(name)) return false
    serverErrors[name] = message
    return true
  }

  function reset() {
    names.forEach((name) => {
      touched[name] = false
      localErrors[name] = ''
      serverErrors[name] = ''
    })
  }

  return { names, errors, blur, touch, validateAll, setServerError, reset }
}

/** 오류가 난 입력란으로 스크롤하고 포커스를 옮긴다. (id 는 입력 요소의 id) */
export function focusField(id) {
  const element = document.getElementById(id)
  if (!element) return
  element.scrollIntoView({ block: 'center', behavior: 'smooth' })
  element.focus({ preventScroll: true })
}
