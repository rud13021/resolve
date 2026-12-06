// 게시판 유형 (백엔드 BoardType 과 동일)
export const BOARD_TYPES = [
  { value: 'QUESTION', label: '질문' },
  { value: 'SOLUTION', label: '풀이' },
  { value: 'FREE', label: '자유' },
]

export const BOARD_TYPE_LABEL = Object.fromEntries(BOARD_TYPES.map((t) => [t.value, t.label]))

// 탈퇴한 회원의 글 · 댓글 작성자 닉네임 (백엔드 BoardMapper.xml 과 동일). 프로필 링크를 걸지 않는다.
export const WITHDRAWN_NICKNAME = '탈퇴한 회원'
