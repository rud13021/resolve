/**
 * 문제 본문 미리보기 텍스트 생성 (LaTeX 수식 블록 중간 잘림 방지)
 */
export function formatMathPreview(raw, maxLen = 110) {
  if (!raw) return ''
  const plain = raw
    .replace(/<style[\s\S]*?<\/style>/gi, ' ')
    .replace(/```html[\s\S]*?```/gi, ' [표 포함] ')
    .replace(/<table[\s\S]*?<\/table>/gi, ' [표 포함] ')
    .replace(/<[^>]+>/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()

  if (plain.length <= maxLen) return plain

  let cut = maxLen
  const mathRegex = /\$\$[\s\S]*?\$\$|\\\[[\s\S]*?\\\]|\\\([\s\S]*?\\\)|\$[^$]+?\$/g
  for (const match of plain.matchAll(mathRegex)) {
    const start = match.index
    const end = start + match[0].length
    if (start < maxLen && end > maxLen) {
      cut = end <= maxLen + 55 ? end : start
      break
    }
  }

  let result = plain.slice(0, cut).trimEnd()
  const dollarCount = (result.match(/\$/g) || []).length
  if (dollarCount % 2 === 1) {
    result = result.slice(0, result.lastIndexOf('$')).trimEnd()
  }

  return `${result}…`
}
