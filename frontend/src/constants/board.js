// 게시판 유형 (백엔드 BoardType 과 동일)
export const BOARD_TYPES = [
  { value: 'QUESTION', label: '질문' },
  { value: 'SOLUTION', label: '풀이' },
  { value: 'FREE', label: '자유' },
]

export const BOARD_TYPE_LABEL = Object.fromEntries(BOARD_TYPES.map((t) => [t.value, t.label]))
