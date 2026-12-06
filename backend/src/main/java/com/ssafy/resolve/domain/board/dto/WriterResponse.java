package com.ssafy.resolve.domain.board.dto;

/** 게시글 · 댓글 작성자. 탈퇴한 회원이면 nickname 이 "탈퇴한 회원" 으로 내려간다. */
public record WriterResponse(Long memberId, String nickname) {
}
