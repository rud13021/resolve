import { reactive } from 'vue'
import {
  expandImages,
  findImages,
  foldImages,
  imageToken,
  maxTokenNumber,
} from '@/utils/imageTokens'

/**
 * 작성 칸에서 이미지 표기를 ![사진 N] 으로 짧게 보이게 하는 대응표 (utils/imageTokens.js)
 * textarea 의 v-model 값은 짧은 글이고, 미리보기 · 장수 · 글자 수 · 등록에는 expand() 한 긴 글을 쓴다.
 *
 *   const tokens = useImageTokens()
 *   form.content = tokens.fold(data.content)          // 수정 화면: 긴 표기를 접어서 보여 준다
 *   const full = computed(() => tokens.expand(form.content))
 *   const token = tokens.add('![사진](/api/community/images/….jpg)', form.content)
 *
 * 번호는 넣을 때마다 늘고, 지운 번호는 다시 쓰지 않는다. (실행 취소로 되살린 토큰이 다른 이미지가 되지 않게)
 */
export function useImageTokens() {
  const table = reactive(new Map())
  let next = 1

  /** 대응표를 비우고 긴 글을 접는다. (수정 화면 진입 · 댓글 수정 시작) */
  function fold(text) {
    table.clear()
    const result = foldImages(text, table, 1)
    next = result.next
    return result.text
  }

  /** 짧은 글 → 등록 · 미리보기용 긴 글 */
  const expand = (text) => expandImages(text, table)

  /** 긴 표기 하나를 새 번호로 등록하고 짧은 토큰을 돌려준다. text: 지금 짧은 글 (그 안에 글자로 쓰인 번호와 겹치지 않게) */
  function add(markup, text) {
    const n = Math.max(next, maxTokenNumber(text) + 1)
    next = n + 1
    table.set(n, markup)
    return imageToken(n)
  }

  /** 짧은 글의 이미지 목록 (썸네일 · 찾아가기) */
  const find = (text) => findImages(text, table)

  function reset() {
    table.clear()
    next = 1
  }

  return { fold, expand, add, find, reset }
}
