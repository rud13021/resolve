package com.ssafy.resolve.domain.board.controller;

import com.ssafy.resolve.domain.board.dto.BoardDetailResponse;
import com.ssafy.resolve.domain.board.dto.BoardRequest;
import com.ssafy.resolve.domain.board.dto.BoardSummaryResponse;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.service.BoardService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "커뮤니티 - 게시글", description = "수학 질문방 · 풀이 공유 · 자유 게시판 (F1314)")
@RestController
@RequestMapping("/api/boards")
@RequiredArgsConstructor
public class BoardController {

    private final BoardService boardService;

    @Operation(summary = "게시글 목록",
            description = "F1314 · sort=latest(기본, 최신순) | likes(좋아요 많은 순, 같으면 최신순). 공지는 어느 정렬이든 맨 위에 옵니다. "
                    + "그 밖의 sort 값은 400 입니다. keyword 는 제목 · 본문에서 검색합니다. page 는 0부터 시작합니다. "
                    + "following=true 면 내가 팔로우한 회원의 글만 보여 주며 로그인이 필요합니다(아니면 401). "
                    + "likeCount 는 탈퇴 회원의 좋아요를 뺀 수입니다.")
    @GetMapping
    public ApiResponse<PageResponse<BoardSummaryResponse>> getBoards(
            @Parameter(description = "QUESTION | SOLUTION | FREE (생략 시 전체)") @RequestParam(required = false) BoardType boardType,
            @RequestParam(required = false) Long problemId,
            @RequestParam(required = false) String keyword,
            @Parameter(description = "true: 내가 팔로우한 회원의 글만 (로그인 필요)")
            @RequestParam(defaultValue = "false") boolean following,
            @Parameter(description = "latest(기본, 최신순) | likes(좋아요 많은 순)")
            @RequestParam(required = false) String sort,
            @LoginMember(required = false) Long loginMemberId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(boardService.getBoards(
                boardType, problemId, keyword, following, sort, loginMemberId, page, size));
    }

    @Operation(summary = "게시글 상세",
            description = "F1314 · 조회수가 1 증가하며(작성자 본인 조회 제외), 태그된 문제 요약과 댓글 목록을 함께 반환합니다. "
                    + "likeCount(탈퇴 회원 제외)와 likedByMe(비로그인이면 false)를 함께 내려 줍니다.")
    @GetMapping("/{boardId}")
    public ApiResponse<BoardDetailResponse> getBoard(@PathVariable Long boardId,
                                                     @LoginMember(required = false) Long loginMemberId) {
        return ApiResponse.ok(boardService.getBoard(boardId, loginMemberId));
    }

    @Operation(summary = "게시글 작성", description = "F1314 · problemId 는 선택입니다. 생성된 boardId 를 반환합니다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Map<String, Long>> createBoard(@LoginMember Long memberId,
                                                      @Valid @RequestBody BoardRequest request) {
        Long boardId = boardService.createBoard(memberId, request);
        return ApiResponse.ok(Map.of("boardId", boardId), "게시글이 등록되었습니다.");
    }

    @Operation(summary = "게시글 수정", description = "F1314 · 작성자 본인만 수정할 수 있습니다. (아니면 403)")
    @PutMapping("/{boardId}")
    public ApiResponse<Void> updateBoard(@LoginMember Long memberId, @PathVariable Long boardId,
                                         @Valid @RequestBody BoardRequest request) {
        boardService.updateBoard(memberId, boardId, request);
        return ApiResponse.ok(null, "게시글이 수정되었습니다.");
    }

    @Operation(summary = "게시글 삭제", description = "F1314 · 작성자 본인만 삭제할 수 있으며, 댓글도 함께 삭제됩니다.")
    @DeleteMapping("/{boardId}")
    public ApiResponse<Void> deleteBoard(@LoginMember Long memberId, @PathVariable Long boardId) {
        boardService.deleteBoard(memberId, boardId);
        return ApiResponse.ok(null, "게시글이 삭제되었습니다.");
    }
}
