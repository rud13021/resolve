-- ============================================================================
-- 009. 커뮤니티 글 · 댓글 이미지 (F1314 ~ F1315, docs/design/community_image.md)
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영)
--   mysql --default-character-set=utf8mb4 -uroot -p resolve_db < docs/migrations/009_community_image.sql
-- 여러 번 실행해도 안전합니다. (CREATE TABLE IF NOT EXISTS)
-- - 글 · 댓글 이미지를 한 테이블에 둔다. board_id · comment_id 는 둘 중 최대 하나만 채운다. (서비스에서 보장)
-- - status: TEMP(업로드만 됨 · 수정으로 빠짐) / ATTACHED(글 · 댓글에 연결됨). 정리 작업은 status_at 기준으로 지운다.
-- - 글 · 댓글이 지워지면 연결만 끊긴다(ON DELETE SET NULL). 실제 파일은 정리 작업이 기록과 함께 지운다.
--   (CASCADE 로 행을 바로 지우면 파일 경로를 잃어 파일이 남는다)
-- - 회원이 지워지면 기록도 지워진다. (FK CASCADE, 회원은 보통 소프트 삭제)
-- ============================================================================
USE resolve_db;

CREATE TABLE IF NOT EXISTS community_image (
    image_id      BIGINT       NOT NULL AUTO_INCREMENT,
    member_id     BIGINT       NOT NULL COMMENT '올린 회원 ID',
    file_name     CHAR(36)     NOT NULL COMMENT '보기 URL 의 파일 이름 (32hex.jpg|png)',
    storage_key   VARCHAR(120) NOT NULL COMMENT '저장소 키 (community/yyyy/MM/파일 이름)',
    content_type  VARCHAR(20)  NOT NULL COMMENT '저장된 형식 (image/jpeg, image/png)',
    byte_size     INT          NOT NULL COMMENT '저장된 파일 크기 (byte)',
    width         INT          NOT NULL COMMENT '저장된 가로 (px)',
    height        INT          NOT NULL COMMENT '저장된 세로 (px)',
    original_type VARCHAR(20)  NOT NULL COMMENT '올라온 원본 형식 (JPEG, PNG, WEBP)',
    original_size INT          NOT NULL COMMENT '올라온 원본 크기 (byte)',
    board_id      BIGINT       NULL     COMMENT '연결된 게시글 ID (댓글 이미지면 NULL)',
    comment_id    BIGINT       NULL     COMMENT '연결된 댓글 ID (글 이미지면 NULL)',
    status        VARCHAR(20)  NOT NULL DEFAULT 'TEMP' COMMENT 'TEMP: 업로드만 됨 · ATTACHED: 글/댓글에 연결됨',
    status_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '상태가 바뀐 시각 (정리 기준)',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (image_id),
    UNIQUE KEY uk_community_image_file (file_name),
    INDEX idx_community_image_board (board_id),
    INDEX idx_community_image_comment (comment_id),
    INDEX idx_community_image_member (member_id, created_at),
    INDEX idx_community_image_cleanup (status, status_at),
    CONSTRAINT fk_community_image_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE,
    CONSTRAINT fk_community_image_board FOREIGN KEY (board_id)
        REFERENCES board (board_id) ON DELETE SET NULL,
    CONSTRAINT fk_community_image_comment FOREIGN KEY (comment_id)
        REFERENCES comment (comment_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='커뮤니티 글 · 댓글 이미지';
