/**
 * 본문 이미지 표기와 작성 칸의 짧은 토큰 (docs/design/community_image.md)
 *
 * 저장되는 본문(서버 · DB · 화면 렌더링)은 언제나 긴 표기 ![설명](/api/community/images/{32hex}.jpg|png) 이다.
 * 작성 칸(textarea)에서만 이것을 ![사진 N] 으로 접어 보여 주고, 등록 · 미리보기 직전에 다시 펼친다.
 * 번호 → 긴 표기 대응표(table: Map<number, string>)는 화면 상태로만 들고 있다. (useImageTokens)
 *
 * 프론트 테스트 도구가 없어 scripts/check-image-tokens.mjs 가 node 로 직접 불러 검사한다.
 * 그래서 이 파일은 '@/…' 경로나 Vue 를 쓰지 않는 순수 함수만 둔다.
 */

export const IMAGE_URL_PREFIX = '/api/community/images/'

/** 본문 이미지 표기. 설명 100자 이내(줄바꿈 · ] 불가), 주소는 우리 서버 이미지 경로만. 1: 설명, 2: 파일 이름 (서버 CommunityImageService.IMAGE_MARKUP 과 같은 규칙) */
export const IMAGE_MARKUP =
  /!\[([^\]\n]{0,100})\]\(\/api\/community\/images\/([0-9a-f]{32}\.(?:jpg|png))\)/g

/**
 * 작성 칸의 짧은 토큰 ![사진 N]. 1: 번호.
 * 바로 뒤에 ( 가 오면 토큰이 아니다. (설명이 "사진 1" 인 외부 이미지 표기 ![사진 1](https://…) 를 건드리지 않게)
 */
export const IMAGE_TOKEN = /!\[사진 ([1-9]\d{0,3})\](?!\()/g

const FILE_NAME_IN_MARKUP = /\/api\/community\/images\/([0-9a-f]{32}\.(?:jpg|png))\)$/

/** 번호 n 의 짧은 토큰 */
export const imageToken = (n) => `![사진 ${n}]`

/** 업로드 응답 url 로 만든 긴 표기 */
export const imageMarkup = (url, alt = '사진') => `![${alt}](${url})`

/** 긴 표기에서 파일 이름 (우리 서버 이미지 표기가 아니면 null) */
export const markupFileName = (markup) => FILE_NAME_IN_MARKUP.exec(markup)?.[1] ?? null

/** 글에 이미 글자로 쓰여 있는 ![사진 N] 중 가장 큰 N (없으면 0). 새 번호가 이 글자와 겹치지 않게 쓴다. */
export function maxTokenNumber(text) {
  let max = 0
  for (const match of (text ?? '').matchAll(IMAGE_TOKEN)) max = Math.max(max, Number(match[1]))
  return max
}

/**
 * 긴 표기 → 짧은 토큰. 같은 표기(같은 이미지 · 같은 설명)는 같은 번호로 접는다.
 * 새 번호는 next 와 글에 원래 쓰여 있던 ![사진 N] 보다 큰 수부터 준다. (원래 글자가 이미지로 바뀌지 않게)
 * table 에 새 번호를 더한다. → { text, next }
 */
export function foldImages(text, table, next = 1) {
  const source = text ?? ''
  let number = Math.max(next, maxTokenNumber(source) + 1)
  const byMarkup = new Map([...table].map(([n, markup]) => [markup, n]))
  const folded = source.replace(IMAGE_MARKUP, (markup) => {
    let n = byMarkup.get(markup)
    if (n === undefined) {
      n = number
      number += 1
      table.set(n, markup)
      byMarkup.set(markup, n)
    }
    return imageToken(n)
  })
  return { text: folded, next: number }
}

/** 짧은 토큰 → 긴 표기. 대응표에 없는 번호 · 일부가 지워진 토큰은 글자 그대로 둔다. */
export function expandImages(text, table) {
  return (text ?? '').replace(IMAGE_TOKEN, (token, n) => table.get(Number(n)) ?? token)
}

/**
 * 작성 칸 글(짧은 글)에 들어 있는 이미지들 (썸네일용). 같은 파일은 처음 나온 자리 하나만.
 * 대응표에 있는 토큰과, 직접 붙여 넣은 긴 표기를 모두 찾는다. → [{ fileName, start, end }] (짧은 글 기준 위치)
 */
export function findImages(text, table) {
  const source = text ?? ''
  const found = []
  for (const match of source.matchAll(IMAGE_TOKEN)) {
    const markup = table.get(Number(match[1]))
    const fileName = markup && markupFileName(markup)
    if (fileName) found.push({ fileName, start: match.index, end: match.index + match[0].length })
  }
  for (const match of source.matchAll(IMAGE_MARKUP)) {
    found.push({ fileName: match[2], start: match.index, end: match.index + match[0].length })
  }
  found.sort((a, b) => a.start - b.start)
  const seen = new Set()
  return found.filter((image) => !seen.has(image.fileName) && seen.add(image.fileName))
}
