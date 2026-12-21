/**
 * 객관식 보기 문자열("① 1 ② 2 / ③ 3 …")을 [{ symbol, text }] 로 나눈다. 둘 이상 나오지 않으면 [] (원문 그대로 보여 줄 것).
 * 문제 풀이 화면(ProblemSolveView 의 parsedChoices)과 같은 규칙이다. 관리자 미리보기가 사용자 화면과 같게 보이도록 맞춘다.
 */
export function parseChoices(raw) {
  if (!raw) return []
  const matches = [...raw.matchAll(/([①②③④⑤])\s*([\s\S]*?)(?=(?:\s*\/\s*)?[①②③④⑤]|$)/g)]
  if (matches.length < 2) return []
  const seen = new Set()
  return matches
    .map((m) => ({ symbol: m[1], text: m[2].replace(/\s*\/\s*$/, '').trim() }))
    .filter((c) => {
      if (seen.has(c.symbol)) return false
      seen.add(c.symbol)
      return true
    })
}
