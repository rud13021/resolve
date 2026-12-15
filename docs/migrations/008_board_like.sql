-- ============================================================================
-- 008. 커뮤니티 게시글 좋아요 (F1314)
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영)
--   mysql --default-character-set=utf8mb4 -uroot -p resolve_db < docs/migrations/008_board_like.sql
-- 여러 번 실행해도 안전합니다. (CREATE TABLE IF NOT EXISTS)
-- - 좋아요 수는 board 에 칸을 두지 않고 조회할 때 이 테이블에서 센다. (탈퇴 회원의 좋아요는 세지 않고 기록만 남긴다)
-- - 한 회원은 한 글에 한 번만 좋아요할 수 있다. (uk_board_like)
-- - 게시글 · 회원이 지워지면 좋아요도 함께 지워진다. (FK CASCADE)
-- ============================================================================
USE resolve_db;

CREATE TABLE IF NOT EXISTS board_like (
    like_id    BIGINT   NOT NULL AUTO_INCREMENT,
    board_id   BIGINT   NOT NULL COMMENT '좋아요한 게시글 ID',
    member_id  BIGINT   NOT NULL COMMENT '좋아요한 회원 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (like_id),
    UNIQUE KEY uk_board_like (board_id, member_id),
    INDEX idx_board_like_member (member_id, created_at DESC),
    CONSTRAINT fk_board_like_board FOREIGN KEY (board_id)
        REFERENCES board (board_id) ON DELETE CASCADE,
    CONSTRAINT fk_board_like_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='게시글 좋아요';
