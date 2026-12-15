/**
 * 수식 툴바 템플릿 검증 (npm run check:math).
 * 모든 템플릿의 latex(□ 를 x 로 바꾼 것)와 preview 를 KaTeX 로 렌더링해 보고, 실패한 항목을 출력한 뒤 exit 1 로 끝낸다.
 * 화면(MathContent)과 같은 매크로를 쓴다. 프론트 테스트 도구가 없어 node 로 직접 실행한다.
 */
import process from 'node:process'
import katex from 'katex'
import { KATEX_MACROS } from '../src/constants/katex.js'
import { COMPACT_TEMPLATE_IDS, MATH_TEMPLATE_GROUPS, SLOT } from '../src/constants/mathTemplates.js'

const failures = []
const seenIds = new Set()
let count = 0

function tryRender(id, field, source) {
  try {
    katex.renderToString(source, { throwOnError: true, macros: { ...KATEX_MACROS } })
  } catch (error) {
    failures.push(`${id}.${field}: ${source}\n    → ${error.message}`)
  }
}

for (const group of MATH_TEMPLATE_GROUPS) {
  for (const item of group.items) {
    count += 1
    if (seenIds.has(item.id)) failures.push(`${item.id}: id 가 겹쳐요.`)
    seenIds.add(item.id)
    if (!item.label || !item.latex || !item.preview) {
      failures.push(`${item.id}: label · latex · preview 가 모두 있어야 해요.`)
      continue
    }
    if (item.preview.includes(SLOT))
      failures.push(`${item.id}.preview: 빈칸(□) 대신 예시 문자를 넣어 주세요.`)
    tryRender(item.id, 'latex', item.latex.replaceAll(SLOT, 'x'))
    tryRender(item.id, 'preview', item.preview)
  }
}

for (const id of COMPACT_TEMPLATE_IDS) {
  if (!seenIds.has(id)) failures.push(`COMPACT_TEMPLATE_IDS: 없는 템플릿 id "${id}"`)
}
if (COMPACT_TEMPLATE_IDS.length !== 8) {
  failures.push(`COMPACT_TEMPLATE_IDS: 8개여야 해요. (지금 ${COMPACT_TEMPLATE_IDS.length}개)`)
}

const summary = MATH_TEMPLATE_GROUPS.map((g) => `${g.label} ${g.items.length}`).join(' · ')
if (failures.length > 0) {
  console.error(`수식 템플릿 ${count}개 중 문제 ${failures.length}건:`)
  failures.forEach((line) => console.error(`  ✗ ${line}`))
  process.exit(1)
}
console.log(`수식 템플릿 ${count}개 모두 렌더링 성공 (${summary})`)
