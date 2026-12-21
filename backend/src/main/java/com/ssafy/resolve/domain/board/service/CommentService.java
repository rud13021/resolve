package com.ssafy.resolve.domain.board.service;

import com.ssafy.resolve.domain.board.dto.Comment;
import com.ssafy.resolve.domain.board.dto.CommentRequest;
import com.ssafy.resolve.domain.board.dto.CommentResponse;
import com.ssafy.resolve.domain.board.image.dto.ImageTarget;
import com.ssafy.resolve.domain.board.image.service.CommunityImageService;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.moderation.service.BannedWordService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentMapper commentMapper;
    private final BoardService boardService;
    private final MemberService memberService;
    private final CommunityImageService communityImageService;
    private final BannedWordService bannedWordService;

    /**
     * F1315 댓글 목록 (작성 순). 관리자가 숨긴 글이면 404
     * @param loginMemberId 작성자 팔로우 여부(writerFollowedByMe) 계산용. 로그인하지 않았으면 null
     */
    public List<CommentResponse> getComments(Long boardId, Long loginMemberId) {
        boardService.getVisibleBoardOrThrow(boardId);
        return commentMapper.findByBoardId(boardId, loginMemberId);
    }

    /** F1315 댓글 작성 → 작성된 댓글 반환. 관리자가 숨긴 글이면 404 */
    @Transactional
    public CommentResponse createComment(Long memberId, Long boardId, CommentRequest request) {
        memberService.getActiveMember(memberId);
        boardService.getVisibleBoardOrThrow(boardId);
        bannedWordService.check("content", request.content());

        Comment comment = Comment.builder()
                .boardId(boardId)
                .memberId(memberId)
                .content(request.content())
                .build();
        commentMapper.insert(comment);
        communityImageService.syncImages(memberId, ImageTarget.comment(comment.getCommentId()), comment.getContent());
        return commentMapper.findResponseById(comment.getCommentId(), memberId);
    }

    /**
     * F1315 댓글 수정 (작성자 본인).
     * 글이 숨겨져 있으면 404(BOARD_NOT_FOUND), 댓글이 숨겨져 있으면 403(HIDDEN_COMMENT_LOCKED) 으로 거절한다.
     */
    @Transactional
    public CommentResponse updateComment(Long memberId, Long commentId, CommentRequest request) {
        memberService.getActiveMember(memberId);
        Comment comment = findCommentOrThrow(commentId);
        boardService.getVisibleBoardOrThrow(comment.getBoardId());
        validateWriter(memberId, comment);
        if (comment.isHidden()) {
            throw new BusinessException(ErrorCode.HIDDEN_COMMENT_LOCKED);
        }
        bannedWordService.check("content", request.content());
        comment.setContent(request.content());
        commentMapper.update(comment);
        communityImageService.syncImages(memberId, ImageTarget.comment(commentId), comment.getContent());
        return commentMapper.findResponseById(commentId, memberId);
    }

    /** F1315 댓글 삭제 (작성자 본인). 숨긴 댓글이거나 숨긴 글의 댓글이어도 작성자는 지울 수 있다. */
    @Transactional
    public void deleteComment(Long memberId, Long commentId) {
        memberService.getActiveMember(memberId);
        validateWriter(memberId, findCommentOrThrow(commentId));
        commentMapper.delete(commentId);
    }

    private Comment findCommentOrThrow(Long commentId) {
        Comment comment = commentMapper.findById(commentId);
        if (comment == null) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
        }
        return comment;
    }

    private void validateWriter(Long memberId, Comment comment) {
        if (!comment.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.NOT_COMMENT_WRITER);
        }
    }
}
