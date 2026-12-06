package com.ssafy.resolve.domain.board.service;

import com.ssafy.resolve.domain.board.dto.Comment;
import com.ssafy.resolve.domain.board.dto.CommentRequest;
import com.ssafy.resolve.domain.board.dto.CommentResponse;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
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

    /** F1315 댓글 목록 (작성 순) */
    public List<CommentResponse> getComments(Long boardId) {
        boardService.getBoardOrThrow(boardId);
        return commentMapper.findByBoardId(boardId);
    }

    /** F1315 댓글 작성 → 작성된 댓글 반환 */
    @Transactional
    public CommentResponse createComment(Long memberId, Long boardId, CommentRequest request) {
        memberService.getActiveMember(memberId);
        boardService.getBoardOrThrow(boardId);

        Comment comment = Comment.builder()
                .boardId(boardId)
                .memberId(memberId)
                .content(request.content())
                .build();
        commentMapper.insert(comment);
        return commentMapper.findResponseById(comment.getCommentId());
    }

    /** F1315 댓글 수정 (작성자 본인) */
    @Transactional
    public CommentResponse updateComment(Long memberId, Long commentId, CommentRequest request) {
        memberService.getActiveMember(memberId);
        Comment comment = getWritableComment(memberId, commentId);
        comment.setContent(request.content());
        commentMapper.update(comment);
        return commentMapper.findResponseById(commentId);
    }

    /** F1315 댓글 삭제 (작성자 본인) */
    @Transactional
    public void deleteComment(Long memberId, Long commentId) {
        memberService.getActiveMember(memberId);
        getWritableComment(memberId, commentId);
        commentMapper.delete(commentId);
    }

    private Comment getWritableComment(Long memberId, Long commentId) {
        Comment comment = commentMapper.findById(commentId);
        if (comment == null) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
        }
        if (!comment.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.NOT_COMMENT_WRITER);
        }
        return comment;
    }
}
