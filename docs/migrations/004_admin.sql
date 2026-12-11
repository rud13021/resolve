-- ============================================================================
-- 004. 관리자 기능 (MVP): 회원 정지 · 게시글 / 댓글 숨김 · 공지
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영되어 있음)
--   mysql -uroot -p resolve_db < docs/migrations/004_admin.sql
--
-- - member.status 에 SUSPENDED(관리자 정지) 추가. 탈퇴(INACTIVE)와 다른 상태이며, 계정 복구로 풀 수 없다.
--   suspended_reason / suspended_at / suspended_by : 정지 사유 · 시각 · 처리한 관리자 ID (해제하면 NULL)
--   suspended_by 는 처리 이력용이라 FK 를 두지 않는다.
-- - board.is_hidden / comment.is_hidden : 관리자 숨김. 숨긴 글은 일반 목록 · 상세에서 빠지고,
--   숨긴 댓글은 "관리자에 의해 숨겨진 댓글입니다." 로 내려간다.
-- - board.is_notice : 공지 (목록 맨 위에 고정)
-- - 일반 게시글 목록이 is_hidden = 0 으로 거르므로 목록 인덱스 앞에 is_hidden 을 둔다.
-- ============================================================================
USE resolve_db;

ALTER TABLE member
    MODIFY COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '계정 상태 (ACTIVE/INACTIVE/SUSPENDED)',
    ADD COLUMN suspended_reason VARCHAR(200) NULL COMMENT '정지 사유 (정지 중일 때만)' AFTER status,
    ADD COLUMN suspended_at     DATETIME     NULL COMMENT '정지 시각 (정지 중일 때만)' AFTER suspended_reason,
    ADD COLUMN suspended_by     BIGINT       NULL COMMENT '정지 처리한 관리자 회원 ID (FK 없음, 정지 중일 때만)' AFTER suspended_at;

ALTER TABLE board
    ADD COLUMN is_hidden TINYINT(1) NOT NULL DEFAULT 0 COMMENT '관리자 숨김 여부 (1: 숨김)' AFTER view_count,
    ADD COLUMN is_notice TINYINT(1) NOT NULL DEFAULT 0 COMMENT '공지 여부 (1: 목록 상단 고정)' AFTER is_hidden,
    DROP INDEX idx_board_type_created,
    ADD INDEX idx_board_type_created (is_hidden, board_type, created_at DESC);

ALTER TABLE comment
    ADD COLUMN is_hidden TINYINT(1) NOT NULL DEFAULT 0 COMMENT '관리자 숨김 여부 (1: 숨김)' AFTER content;

-- 첫 관리자 지정 (관리자 가입 · 승격 API 는 없다)
-- 더미 회원 1 · 2번(test1 / test2@resolve.com)은 비밀번호가 가짜 해시라 로그인할 수 없으므로 쓰지 않는다.
-- 회원가입으로 만든(실제로 로그인되는) 계정의 이메일을 넣어 실행한다. 아래는 로컬 개발용 관리자 계정 예시이며,
-- 그 계정이 없으면 0행이 바뀌므로 이메일을 바꿔 다시 실행한다.
UPDATE member SET role = 'ROLE_ADMIN' WHERE email = 'admin@resolve.com' AND status = 'ACTIVE';
