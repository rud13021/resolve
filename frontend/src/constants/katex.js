/**
 * KaTeX 공통 설정. 화면(MathContent · MathToolbar)과 템플릿 검증 스크립트(scripts/check-math-templates.mjs)가 함께 쓴다.
 * 이 파일은 '@' 경로 별칭 없이 불러올 수 있어야 한다. (node 로 직접 실행하는 스크립트가 import 한다)
 */
export const KATEX_MACROS = {
  '\\differentialD': '\\mathrm{d}',
}
