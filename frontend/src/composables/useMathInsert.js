import { toValue } from 'vue'
import { SLOT } from '@/constants/mathTemplates'

/** 넣은 결과가 textarea 의 maxlength 를 넘을 때 보여 줄 안내 */
export const MATH_INSERT_TOO_LONG = '글자 수 제한을 넘어서 수식을 넣을 수 없어요.'

/** 본문에 채우지 않은 빈칸(□)이 남아 있는지 */
export function hasEmptySlot(text) {
  return typeof text === 'string' && text.includes(SLOT)
}

/** text[index] 앞에 붙은 역슬래시가 홀수 개면 이스케이프된 문자다. (\$ 는 수식 구분 기호가 아니다) */
function isEscaped(text, index) {
  let backslashes = 0
  for (let i = index - 1; i >= 0 && text[i] === '\\'; i -= 1) backslashes += 1
  return backslashes % 2 === 1
}

/**
 * position 앞이 수식 안인지. 이스케이프되지 않은 구분 기호 개수가 홀수면 수식 안이다.
 * $$ 는 한 개의 구분 기호로 센다. 그래서 $$ 블록 안도 $ 와 같은 규칙(홀수 = 안)으로 판단된다.
 */
export function isInsideMath(text, position) {
  let delimiters = 0
  let i = 0
  while (i < position) {
    if (text[i] === '$' && !isEscaped(text, i)) {
      delimiters += 1
      // $$ 는 한 개로 센다. (커서가 $$ 사이에 있으면 앞의 $ 하나만 센다)
      i += text[i + 1] === '$' && i + 1 < position ? 2 : 1
    } else {
      i += 1
    }
  }
  return delimiters % 2 === 1
}

/**
 * textarea 의 start ~ end 자리에 text 를 넣는다. (수식 템플릿 · 이미지 표기가 함께 쓰는 넣기 로직)
 * - 실행 취소(Ctrl+Z)가 되도록 execCommand('insertText') 로 넣고, 안 되면 setRangeText 로 넣는다.
 * - 넣은 결과가 maxlength 를 넘으면 넣지 않고 false 를 돌려준다. 넣으면 커서는 넣은 글 바로 뒤에 둔다.
 */
export function insertTextAt(element, text, start, end = start) {
  const value = element.value
  const maxLength = element.maxLength
  if (maxLength > 0 && value.length - (end - start) + text.length > maxLength) return false

  // 한글 등 IME 조합 중으로 표시된 채면 v-model 이 input 이벤트를 무시해 화면 글과 폼 값이 어긋난다.
  // 넣기 전에 조합을 끝내(compositionend) v-model 이 다시 값을 따라오게 한다. 조합 중이 아니면 아무 일도 없다.
  element.dispatchEvent(new CompositionEvent('compositionend', { bubbles: true, data: '' }))
  element.focus()
  element.setSelectionRange(start, end)
  let done
  try {
    done = document.execCommand('insertText', false, text)
  } catch {
    done = false
  }
  // execCommand 가 없거나 무시된 경우(일부 브라우저 · 포커스 문제) 직접 넣는다.
  if (!done || element.value.slice(start, start + text.length) !== text) {
    element.value = value
    element.setRangeText(text, start, end, 'end')
  }
  // 넣은 뒤 폼 값(v-model)이 textarea 값과 반드시 같도록 input 이벤트를 한 번 더 보낸다.
  // (execCommand 가 보낸 이벤트가 어디선가 걸러져도 여기서 맞춰진다. 같은 값이면 v-model 은 바뀌는 게 없다)
  element.dispatchEvent(new Event('input', { bubbles: true }))
  element.setSelectionRange(start + text.length, start + text.length)
  return true
}

/**
 * textarea 에 수식 템플릿을 넣고 빈칸(□) 사이를 오가는 기능. DOM 조작은 이 파일에서만 한다.
 * 게시판 코드에 의존하지 않으므로 오답노트 메모 · 학습 일지 등 다른 textarea 에도 붙일 수 있다.
 *
 *   const contentEl = ref(null)                       // <textarea ref="contentEl">
 *   const { insert, onKeydown } = useMathInsert(contentEl)
 *   <textarea ref="contentEl" @keydown="onKeydown" />
 *
 * 빈칸 위치는 상태로 들고 있지 않고 매번 textarea 값에서 □ 를 찾는다. (사용자가 중간에 글을 고쳐도 꼬이지 않게)
 *
 * @param target textarea 요소 · 그 ref · 요소를 돌려주는 함수
 */
export function useMathInsert(target) {
  const getElement = () => toValue(target) ?? null

  function selectSlot(element, index) {
    element.focus()
    element.setSelectionRange(index, index + SLOT.length)
  }

  /**
   * 커서 위치(선택 영역이 있으면 그 자리)에 템플릿을 넣는다.
   * - 수식 밖이면 $...$ 로 감싸서, 수식 안이면 템플릿만 넣는다.
   * - 글자를 선택한 채 부르면 선택한 글자가 첫 번째 □ 자리에 들어간다.
   * - 넣은 뒤 첫 번째로 남은 □ 를 선택한다. (없으면 넣은 글 뒤로 커서를 옮긴다)
   * - 실제로 넣는 일은 insertTextAt 이 한다. (실행 취소 지원 · maxlength 검사)
   * @returns {{ inserted: boolean, message?: string }}
   */
  function insert(template) {
    const element = getElement()
    if (!element) return { inserted: false }

    const value = element.value
    const start = element.selectionStart ?? value.length
    const end = element.selectionEnd ?? start
    const selected = value.slice(start, end)

    let text = selected ? template.replace(SLOT, selected) : template
    if (!isInsideMath(value, start)) text = `$${text}$`

    if (!insertTextAt(element, text, start, end)) {
      element.focus()
      return { inserted: false, message: MATH_INSERT_TOO_LONG }
    }

    const slot = element.value.indexOf(SLOT, start)
    if (slot !== -1 && slot < start + text.length) selectSlot(element, slot)
    return { inserted: true }
  }

  /** 커서 뒤의 다음 □ 를 선택한다. 없으면 처음부터 다시 찾는다. □ 가 하나도 없으면 false */
  function focusNextSlot() {
    const element = getElement()
    if (!element || !hasEmptySlot(element.value)) return false
    const from = element.selectionEnd ?? 0
    let index = element.value.indexOf(SLOT, from)
    if (index === -1) index = element.value.indexOf(SLOT)
    selectSlot(element, index)
    return true
  }

  /** 커서 앞의 이전 □ 를 선택한다. 없으면 끝에서부터 다시 찾는다. □ 가 하나도 없으면 false */
  function focusPrevSlot() {
    const element = getElement()
    if (!element || !hasEmptySlot(element.value)) return false
    const before = (element.selectionStart ?? 0) - 1
    let index = before >= 0 ? element.value.lastIndexOf(SLOT, before) : -1
    if (index === -1) index = element.value.lastIndexOf(SLOT)
    selectSlot(element, index)
    return true
  }

  /**
   * textarea 의 keydown 에 연결한다. Tab → 다음 □, Shift+Tab → 이전 □.
   * □ 가 없으면 Tab 을 가로채지 않는다. (기본 포커스 이동 유지)
   */
  function onKeydown(event) {
    if (
      event.key !== 'Tab' ||
      event.isComposing ||
      event.altKey ||
      event.ctrlKey ||
      event.metaKey
    ) {
      return
    }
    const element = getElement()
    if (!element || !hasEmptySlot(element.value)) return
    event.preventDefault()
    if (event.shiftKey) focusPrevSlot()
    else focusNextSlot()
  }

  return { insert, focusNextSlot, focusPrevSlot, hasEmptySlot, onKeydown }
}
