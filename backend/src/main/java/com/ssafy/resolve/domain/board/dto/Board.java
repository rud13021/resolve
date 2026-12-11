package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** board 테이블 1행 (저장 · 권한 확인용). hidden 은 조회 전용(is_hidden, 관리자가 숨김)이고 insert · update 에는 쓰지 않는다. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Board {
    private Long boardId;
    private Long memberId;
    private Long problemId;
    private String boardType;
    private String title;
    private String content;
    private Integer viewCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean hidden;
}
