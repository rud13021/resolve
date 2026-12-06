package com.ssafy.resolve.domain.board.dto;

/**
 * 게시글 · 댓글 작성자.
 * withdrawn: 탈퇴한 회원이면 true (이때 nickname 은 표시용 "탈퇴한 회원" 으로 내려간다)
 * 프론트는 닉네임 문자열이 아니라 withdrawn 으로 탈퇴 여부를 판단한다.
 */
public record WriterResponse(Long memberId, String nickname, boolean withdrawn) {
}
