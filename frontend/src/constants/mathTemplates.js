/**
 * 수식 툴바(MathToolbar)의 템플릿. 중 · 고등 수학에서 자주 쓰는 수식을 버튼 하나로 넣고 빈칸(□)만 채우게 한다.
 *
 * - label  : 버튼 이름 (aria-label "{label} 넣기" · 툴팁에 쓴다)
 * - latex  : 넣을 LaTeX. 채울 자리는 □(SLOT) 로 표시한다. KaTeX 가 지원하는 명령만 쓴다.
 *            (https://katex.org/docs/supported.html — 예: 적분은 \integral 이 아니라 \int)
 *            \times 처럼 명령 이름으로 끝나는 기호는 바로 뒤에 글자를 이어 써도 명령이 깨지지 않도록 끝에 공백을 둔다.
 * - preview: 버튼에 그릴 KaTeX. □ 대신 예시 문자를 넣는다.
 *
 * 모든 템플릿이 렌더링되는지는 npm run check:math 로 확인한다. (scripts/check-math-templates.mjs)
 * 이 파일은 '@' 경로 별칭 없이 불러올 수 있어야 한다. (node 로 직접 실행하는 스크립트가 import 한다)
 */

/** 빈칸 표시 문자 (U+25A1 WHITE SQUARE) */
export const SLOT = '□'

export const MATH_TEMPLATE_GROUPS = [
  {
    key: 'basic',
    label: '기본',
    items: [
      { id: 'frac', label: '분수', latex: '\\frac{□}{□}', preview: '\\frac{a}{b}' },
      { id: 'power', label: '거듭제곱', latex: '□^{□}', preview: 'x^{n}' },
      { id: 'subscript', label: '아래첨자', latex: '□_{□}', preview: 'x_{n}' },
      { id: 'sqrt', label: '제곱근', latex: '\\sqrt{□}', preview: '\\sqrt{x}' },
      { id: 'nthroot', label: 'n제곱근', latex: '\\sqrt[□]{□}', preview: '\\sqrt[n]{x}' },
      { id: 'abs', label: '절댓값', latex: '\\left| □ \\right|', preview: '\\left| x \\right|' },
      { id: 'paren', label: '괄호', latex: '\\left( □ \\right)', preview: '\\left( x \\right)' },
      { id: 'times', label: '곱하기', latex: '\\times ', preview: '\\times' },
      { id: 'div', label: '나누기', latex: '\\div ', preview: '\\div' },
      { id: 'pm', label: '플러스 마이너스', latex: '\\pm ', preview: '\\pm' },
      { id: 'le', label: '작거나 같다', latex: '\\le ', preview: '\\le' },
      { id: 'ge', label: '크거나 같다', latex: '\\ge ', preview: '\\ge' },
      { id: 'ne', label: '같지 않다', latex: '\\ne ', preview: '\\ne' },
      { id: 'approx', label: '근삿값', latex: '\\approx ', preview: '\\approx' },
      { id: 'cdot', label: '가운데 점(곱하기)', latex: '\\cdot ', preview: '\\cdot' },
    ],
  },
  {
    key: 'symbol',
    label: '기호',
    items: [
      { id: 'infty-symbol', label: '무한대', latex: '\\infty ', preview: '\\infty' },
      { id: 'partial-symbol', label: '편미분 기호(∂)', latex: '\\partial ', preview: '\\partial' },
      { id: 'nabla', label: '나블라(∇)', latex: '\\nabla ', preview: '\\nabla' },
      { id: 'propto', label: '비례(∝)', latex: '\\propto ', preview: '\\propto' },
      { id: 'equiv', label: '합동식 · 항등(≡)', latex: '\\equiv ', preview: '\\equiv' },
      { id: 'sim', label: '물결(∼)', latex: '\\sim ', preview: '\\sim' },
      { id: 'simeq', label: '근사(≃)', latex: '\\simeq ', preview: '\\simeq' },
      { id: 'cong', label: '합동(≅)', latex: '\\cong ', preview: '\\cong' },
      {
        id: 'fallingdotseq',
        label: '근삿값(≒, 교과서 표기)',
        latex: '\\fallingdotseq ',
        preview: '\\fallingdotseq',
      },
      { id: 'll', label: '매우 작다(≪)', latex: '\\ll ', preview: '\\ll' },
      { id: 'gg', label: '매우 크다(≫)', latex: '\\gg ', preview: '\\gg' },
      { id: 'to', label: '화살표(→)', latex: '\\to ', preview: '\\to' },
      { id: 'leftarrow', label: '왼쪽 화살표(←)', latex: '\\leftarrow ', preview: '\\leftarrow' },
      {
        id: 'leftrightarrow',
        label: '양쪽 화살표(↔)',
        latex: '\\leftrightarrow ',
        preview: '\\leftrightarrow',
      },
      { id: 'mapsto', label: '대응(↦)', latex: '\\mapsto ', preview: '\\mapsto' },
      { id: 'circ', label: '합성(∘)', latex: '\\circ ', preview: '\\circ' },
      { id: 'prime-symbol', label: '프라임(′)', latex: '\\prime ', preview: '\\prime' },
      { id: 'cdots', label: '가운데 점들(⋯)', latex: '\\cdots ', preview: '\\cdots' },
      { id: 'ldots', label: '아래 점들(…)', latex: '\\ldots ', preview: '\\ldots' },
      { id: 'vdots', label: '세로 점들(⋮)', latex: '\\vdots ', preview: '\\vdots' },
      { id: 'percent', label: '퍼센트(%)', latex: '\\%', preview: '\\%' },
      { id: 'degree', label: '각도(도)', latex: '□^{\\circ}', preview: '30^{\\circ}' },
      {
        id: 'floor',
        label: '가우스 기호 · 바닥(⌊ ⌋)',
        latex: '\\lfloor □ \\rfloor',
        preview: '\\lfloor x \\rfloor',
      },
      { id: 'ceil', label: '천장(⌈ ⌉)', latex: '\\lceil □ \\rceil', preview: '\\lceil x \\rceil' },
    ],
  },
  {
    key: 'greek',
    label: '그리스 문자',
    items: [
      { id: 'alpha', label: '알파', latex: '\\alpha ', preview: '\\alpha' },
      { id: 'beta', label: '베타', latex: '\\beta ', preview: '\\beta' },
      { id: 'gamma', label: '감마', latex: '\\gamma ', preview: '\\gamma' },
      { id: 'delta', label: '델타', latex: '\\delta ', preview: '\\delta' },
      { id: 'epsilon', label: '엡실론(ϵ)', latex: '\\epsilon ', preview: '\\epsilon' },
      { id: 'varepsilon', label: '엡실론(ε)', latex: '\\varepsilon ', preview: '\\varepsilon' },
      { id: 'zeta', label: '제타', latex: '\\zeta ', preview: '\\zeta' },
      { id: 'eta', label: '에타', latex: '\\eta ', preview: '\\eta' },
      { id: 'theta', label: '세타', latex: '\\theta ', preview: '\\theta' },
      { id: 'lambda', label: '람다', latex: '\\lambda ', preview: '\\lambda' },
      { id: 'mu', label: '뮤', latex: '\\mu ', preview: '\\mu' },
      { id: 'nu', label: '뉴', latex: '\\nu ', preview: '\\nu' },
      { id: 'xi', label: '크사이', latex: '\\xi ', preview: '\\xi' },
      { id: 'pi', label: '파이(π)', latex: '\\pi ', preview: '\\pi' },
      { id: 'rho', label: '로', latex: '\\rho ', preview: '\\rho' },
      { id: 'sigma', label: '시그마', latex: '\\sigma ', preview: '\\sigma' },
      { id: 'tau', label: '타우', latex: '\\tau ', preview: '\\tau' },
      { id: 'phi', label: '파이(ϕ)', latex: '\\phi ', preview: '\\phi' },
      { id: 'varphi', label: '파이(φ)', latex: '\\varphi ', preview: '\\varphi' },
      { id: 'chi', label: '카이', latex: '\\chi ', preview: '\\chi' },
      { id: 'psi', label: '프사이', latex: '\\psi ', preview: '\\psi' },
      { id: 'omega', label: '오메가', latex: '\\omega ', preview: '\\omega' },
      { id: 'upper-gamma', label: '대문자 감마', latex: '\\Gamma ', preview: '\\Gamma' },
      { id: 'upper-delta', label: '대문자 델타', latex: '\\Delta ', preview: '\\Delta' },
      { id: 'upper-theta', label: '대문자 세타', latex: '\\Theta ', preview: '\\Theta' },
      { id: 'upper-lambda', label: '대문자 람다', latex: '\\Lambda ', preview: '\\Lambda' },
      { id: 'upper-xi', label: '대문자 크사이', latex: '\\Xi ', preview: '\\Xi' },
      { id: 'upper-pi', label: '대문자 파이', latex: '\\Pi ', preview: '\\Pi' },
      { id: 'upper-sigma', label: '대문자 시그마', latex: '\\Sigma ', preview: '\\Sigma' },
      { id: 'upper-phi', label: '대문자 파이', latex: '\\Phi ', preview: '\\Phi' },
      { id: 'upper-psi', label: '대문자 프사이', latex: '\\Psi ', preview: '\\Psi' },
      { id: 'upper-omega', label: '대문자 오메가', latex: '\\Omega ', preview: '\\Omega' },
    ],
  },
  {
    key: 'calculus',
    label: '미적분',
    items: [
      {
        id: 'defint',
        label: '정적분',
        latex: '\\int_{□}^{□} □ \\,dx',
        preview: '\\int_{a}^{b} f(x)\\,dx',
      },
      { id: 'indefint', label: '부정적분', latex: '\\int □ \\,dx', preview: '\\int f(x)\\,dx' },
      { id: 'lim', label: '극한', latex: '\\lim_{□ \\to □} □', preview: '\\lim_{x \\to a} f(x)' },
      { id: 'infty', label: '무한대', latex: '\\infty ', preview: '\\infty' },
      { id: 'ddx', label: '미분', latex: '\\frac{d}{dx}', preview: '\\frac{d}{dx}' },
      { id: 'prime', label: '도함수', latex: "f'(x)", preview: "f'(x)" },
      {
        id: 'partial',
        label: '편미분',
        latex: '\\frac{\\partial □}{\\partial □}',
        preview: '\\frac{\\partial f}{\\partial x}',
      },
    ],
  },
  {
    key: 'sequence',
    label: '수열·확률',
    items: [
      {
        id: 'sum',
        label: '시그마(합)',
        latex: '\\sum_{k=1}^{□} □',
        preview: '\\sum_{k=1}^{n} a_k',
      },
      { id: 'seq', label: '수열', latex: 'a_{□}', preview: 'a_{n}' },
      { id: 'factorial', label: '팩토리얼', latex: '□!', preview: 'n!' },
      {
        id: 'comb',
        label: '조합',
        latex: '{}_{□}\\mathrm{C}_{□}',
        preview: '{}_{n}\\mathrm{C}_{r}',
      },
      {
        id: 'perm',
        label: '순열',
        latex: '{}_{□}\\mathrm{P}_{□}',
        preview: '{}_{n}\\mathrm{P}_{r}',
      },
      { id: 'prob', label: '확률', latex: 'P(□)', preview: 'P(A)' },
      { id: 'mean', label: '평균', latex: '\\overline{□}', preview: '\\overline{X}' },
    ],
  },
  {
    key: 'trig',
    label: '삼각·지수·로그',
    // 함수만 둔다. 그리스 문자(θ · π 등)는 '그리스 문자', 각도(°)는 '기호' 그룹에 있다.
    items: [
      { id: 'sin', label: '사인', latex: '\\sin □', preview: '\\sin x' },
      { id: 'cos', label: '코사인', latex: '\\cos □', preview: '\\cos x' },
      { id: 'tan', label: '탄젠트', latex: '\\tan □', preview: '\\tan x' },
      { id: 'log', label: '로그', latex: '\\log_{□} □', preview: '\\log_{a} b' },
      { id: 'ln', label: '자연로그', latex: '\\ln □', preview: '\\ln x' },
      { id: 'exp', label: '지수(e)', latex: 'e^{□}', preview: 'e^{x}' },
    ],
  },
  {
    key: 'set',
    label: '집합·논리',
    items: [
      { id: 'in', label: '원소이다', latex: '\\in ', preview: '\\in' },
      { id: 'notin', label: '원소가 아니다', latex: '\\notin ', preview: '\\notin' },
      { id: 'subset', label: '부분집합', latex: '\\subset ', preview: '\\subset' },
      { id: 'cup', label: '합집합', latex: '\\cup ', preview: '\\cup' },
      { id: 'cap', label: '교집합', latex: '\\cap ', preview: '\\cap' },
      { id: 'emptyset', label: '공집합', latex: '\\emptyset ', preview: '\\emptyset' },
      { id: 'complement', label: '여집합', latex: '□^{c}', preview: 'A^{c}' },
      { id: 'implies', label: '이면(⇒)', latex: '\\Rightarrow ', preview: '\\Rightarrow' },
      { id: 'iff', label: '필요충분(⇔)', latex: '\\Leftrightarrow ', preview: '\\Leftrightarrow' },
      { id: 'therefore', label: '따라서', latex: '\\therefore ', preview: '\\therefore' },
      { id: 'because', label: '왜냐하면', latex: '\\because ', preview: '\\because' },
      { id: 'forall', label: '모든', latex: '\\forall ', preview: '\\forall' },
      { id: 'exists', label: '존재한다', latex: '\\exists ', preview: '\\exists' },
    ],
  },
  {
    key: 'geometry',
    label: '벡터·행렬·기하',
    items: [
      { id: 'vec', label: '벡터', latex: '\\vec{□}', preview: '\\vec{a}' },
      { id: 'segment', label: '선분', latex: '\\overline{□}', preview: '\\overline{AB}' },
      {
        id: 'matrix',
        label: '2×2 행렬',
        latex: '\\begin{pmatrix} □ & □ \\\\ □ & □ \\end{pmatrix}',
        preview: '\\begin{pmatrix} a & b \\\\ c & d \\end{pmatrix}',
      },
      {
        id: 'cases',
        label: '연립방정식',
        latex: '\\begin{cases} □ \\\\ □ \\end{cases}',
        preview: '\\begin{cases} x+y \\\\ x-y \\end{cases}',
      },
      { id: 'triangle', label: '삼각형', latex: '\\triangle ', preview: '\\triangle' },
      { id: 'angle', label: '각', latex: '\\angle ', preview: '\\angle' },
      { id: 'perp', label: '수직', latex: '\\perp ', preview: '\\perp' },
      { id: 'parallel', label: '평행', latex: '\\parallel ', preview: '\\parallel' },
    ],
  },
]

/** 댓글처럼 좁은 곳에서 먼저 보여 줄 자주 쓰는 8개 (나머지는 "더보기") */
export const COMPACT_TEMPLATE_IDS = [
  'frac',
  'power',
  'subscript',
  'sqrt',
  'abs',
  'defint',
  'lim',
  'sum',
]

/** id → 템플릿 */
export const MATH_TEMPLATES_BY_ID = Object.fromEntries(
  MATH_TEMPLATE_GROUPS.flatMap((group) => group.items.map((item) => [item.id, item])),
)
