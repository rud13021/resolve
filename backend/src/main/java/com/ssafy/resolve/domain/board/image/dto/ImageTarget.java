package com.ssafy.resolve.domain.board.image.dto;

/**
 * 이미지를 붙일 대상. 게시글 또는 댓글 중 하나만 채운다.
 * @param label 개수 초과 안내에 쓰는 이름 (게시글 | 댓글)
 */
public record ImageTarget(Long boardId, Long commentId, String label) {

    public static ImageTarget board(Long boardId) {
        return new ImageTarget(boardId, null, "게시글");
    }

    public static ImageTarget comment(Long commentId) {
        return new ImageTarget(null, commentId, "댓글");
    }

    public boolean isBoard() {
        return boardId != null;
    }

    /** 이 이미지가 이 대상에 붙어 있는지 */
    public boolean owns(CommunityImage image) {
        return isBoard() ? boardId.equals(image.getBoardId()) : commentId.equals(image.getCommentId());
    }
}
