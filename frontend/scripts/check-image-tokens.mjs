/**
 * 작성 칸 이미지 토큰 접기 · 펼치기 검증 (npm run check:images).
 * utils/imageTokens.js 의 순수 함수로 왕복 · 경계 경우를 확인하고, 실패가 있으면 출력한 뒤 exit 1 로 끝낸다.
 * 프론트 테스트 도구가 없어 node 로 직접 실행한다. (check:math 와 같은 방식)
 */
import process from 'node:process'
import {
  expandImages,
  findImages,
  foldImages,
  imageMarkup,
  imageToken,
  markupFileName,
  maxTokenNumber,
} from '../src/utils/imageTokens.js'

const A = 'a'.repeat(32) + '.jpg'
const B = 'b'.repeat(32) + '.png'
const C = 'c'.repeat(32) + '.jpg'
const url = (fileName) => `/api/community/images/${fileName}`
const failures = []
let count = 0

function check(name, actual, expected) {
  count += 1
  const a = JSON.stringify(actual)
  const e = JSON.stringify(expected)
  if (a !== e) failures.push(`${name}\n    기대: ${e}\n    실제: ${a}`)
}

/** 긴 글을 접고 다시 펼치면 원래 글과 같아야 한다. */
function roundTrip(name, text) {
  const table = new Map()
  const { text: folded } = foldImages(text, table)
  check(`${name} (왕복)`, expandImages(folded, table), text)
  return { folded, table }
}

// 1) 기본 접기 · 같은 이미지는 같은 번호 · 설명이 다르면 다른 번호
{
  const text = `풀이\n${imageMarkup(url(A))}\n그래프 ${imageMarkup(url(B))}\n다시 ${imageMarkup(url(A))}\n${imageMarkup(url(A), '손풀이')}`
  const { folded, table } = roundTrip('기본', text)
  check('기본 접기', folded, '풀이\n![사진 1]\n그래프 ![사진 2]\n다시 ![사진 1]\n![사진 3]')
  check('대응표 크기', table.size, 3)
}

// 2) 외부 URL · 우리 서버가 아닌 표기 · 형식이 다른 파일 이름은 그대로
roundTrip(
  '외부 표기',
  `![x](https://example.com/a.png) ![사진](/api/community/images/${'A'.repeat(32)}.jpg) ![사진](/api/community/images/${'a'.repeat(32)}.gif)`,
)
check(
  '외부 표기 접기',
  foldImages('![x](https://example.com/a.png)', new Map()).text,
  '![x](https://example.com/a.png)',
)

// 3) 글자로 원래 쓰여 있던 ![사진 N] 은 이미지가 되지 않는다 (새 번호가 그보다 크다)
{
  const text = `원래 글 ![사진 1] 과 ![사진 7]\n${imageMarkup(url(A))}`
  const { folded, table } = roundTrip('원래 토큰', text)
  check('원래 토큰 접기', folded, '원래 글 ![사진 1] 과 ![사진 7]\n![사진 8]')
  check('원래 토큰은 대응표에 없음', table.has(1), false)
}

// 4) 대응표에 없는 번호 · 일부가 지워진 토큰은 펼치지 않는다
{
  const table = new Map([[1, imageMarkup(url(A))]])
  check('없는 번호', expandImages('![사진 9]', table), '![사진 9]')
  check('지워진 토큰 1', expandImages('![사진 1', table), '![사진 1')
  check('지워진 토큰 2', expandImages('[사진 1]', table), '[사진 1]')
  check('지워진 토큰 3', expandImages('![사진1]', table), '![사진1]')
  check('0 · 앞자리 0', expandImages('![사진 0] ![사진 01]', table), '![사진 0] ![사진 01]')
  check(
    '뒤에 ( 가 오면 토큰 아님',
    expandImages('![사진 1](https://x.png)', table),
    '![사진 1](https://x.png)',
  )
  check('정상 토큰', expandImages('앞![사진 1]뒤', table), `앞${imageMarkup(url(A))}뒤`)
  check('두 번 쓰기', expandImages('![사진 1]![사진 1]', table), imageMarkup(url(A)).repeat(2))
}

// 5) 설명이 "사진 1" 인 우리 서버 표기도 왕복된다
roundTrip('설명이 사진 1', `${imageMarkup(url(A), '사진 1')}\n${imageMarkup(url(B))}`)

// 6) 수식 · 빈칸 · 줄바꿈과 섞여도 왕복
roundTrip('수식', `$x^2 + □$\n${imageMarkup(url(C))}\n$$\\frac{a}{b}$$ ${imageMarkup(url(A))}`)
roundTrip('빈 글', '')
roundTrip('이미지 없음', '그냥 글 $x$')

// 7) 이미 접힌 대응표에 이어서 접기: 같은 표기는 기존 번호, 새 표기는 next 부터
{
  const table = new Map([[1, imageMarkup(url(A))]])
  const result = foldImages(`${imageMarkup(url(A))} ${imageMarkup(url(B))}`, table, 4)
  check('이어 접기', result.text, '![사진 1] ![사진 4]')
  check('이어 접기 next', result.next, 5)
}

// 8) 썸네일 찾기: 토큰 · 직접 붙인 긴 표기, 같은 파일은 처음 자리만, 위치는 짧은 글 기준
{
  const table = new Map([
    [1, imageMarkup(url(A))],
    [2, imageMarkup(url(B))],
  ])
  const text = `![사진 2] 글 ![사진 9] ${imageMarkup(url(C))} ![사진 1] ![사진 2]`
  check(
    '찾기',
    findImages(text, table).map((image) => [image.fileName, text.slice(image.start, image.end)]),
    [
      [B, '![사진 2]'],
      [C, imageMarkup(url(C))],
      [A, '![사진 1]'],
    ],
  )
}

// 9) 작은 함수들
check('imageToken', imageToken(12), '![사진 12]')
check('markupFileName', markupFileName(imageMarkup(url(A))), A)
check('markupFileName 외부', markupFileName('![x](https://example.com/a.png)'), null)
check('maxTokenNumber', maxTokenNumber('![사진 3] ![사진 12](x) ![사진 5]'), 5)

if (failures.length > 0) {
  console.error(`이미지 토큰 검사 ${failures.length}건 실패 (전체 ${count}건)\n`)
  for (const failure of failures) console.error(`- ${failure}`)
  process.exit(1)
}
console.log(`이미지 토큰 검사 ${count}건 모두 통과`)
