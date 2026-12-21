-- ============================================================================
-- 010. 관리자 2단계: 게시글 · 댓글 신고, 문제 활성 / 비활성, 문제 오류 신고 (F1320, F1323 ~ F1326)
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영)
--   mysql --default-character-set=utf8mb4 -uroot -p resolve_db < docs/migrations/010_report_problem_admin.sql
--
-- - report : 게시글 · 댓글 신고. 대상은 target_type(BOARD/COMMENT) + target_id 로 가리킨다. (대상 종류가 둘이라 FK 없음,
--   대상이 지워져도 신고 기록은 남는다) 같은 사람이 같은 대상을 두 번 신고하지 못하게 UNIQUE 를 건다.
--   status: PENDING(대기) / RESOLVED(처리) / REJECTED(반려). 관리자는 대상별로 대기 중 신고를 한 번에 처리한다.
--   handled_by 는 처리 이력용이라 FK 를 두지 않는다. (member.suspended_by 와 같음)
-- - math_problems.is_active : 1 활성 / 0 비활성. 비활성 문제는 문제 은행 목록 · 진단 · 트레일 · 추천에서 빠지고,
--   이미 연결된 기록(풀이 기록 · 오답노트 · 게시글 문제 태그)과 문제 상세는 그대로 보인다.
-- - problem_report : 문제 오류 신고 (문제 · 정답 · 해설 오류). 같은 사람이 같은 문제에 대기 중 신고를 하나만 둘 수 있다(서비스에서 확인).
--   문제가 지워지면 신고도 지워진다. (문제는 보통 비활성화만 한다)
--
-- ALTER TABLE ... ADD COLUMN 은 한 번만 실행해야 한다. (다시 실행하면 "Duplicate column" 오류로 멈추며, 앞의 CREATE 는 안전)
-- ============================================================================
USE resolve_db;

CREATE TABLE IF NOT EXISTS report (
    report_id     BIGINT       NOT NULL AUTO_INCREMENT,
    reporter_id   BIGINT       NOT NULL COMMENT '신고한 회원 ID',
    target_type   VARCHAR(20)  NOT NULL COMMENT '신고 대상 종류 (BOARD/COMMENT)',
    target_id     BIGINT       NOT NULL COMMENT '신고 대상 ID (board_id 또는 comment_id, FK 없음)',
    reason_type   VARCHAR(20)  NOT NULL COMMENT '신고 사유 (ABUSE/SPAM/FLOOD/INAPPROPRIATE/ETC)',
    reason_detail VARCHAR(200) NULL     COMMENT '신고 상세 사유 (선택)',
    status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '처리 상태 (PENDING/RESOLVED/REJECTED)',
    handled_by    BIGINT       NULL     COMMENT '처리한 관리자 회원 ID (FK 없음)',
    handled_at    DATETIME     NULL     COMMENT '처리 시각',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (report_id),
    UNIQUE KEY uk_report_reporter_target (reporter_id, target_type, target_id),
    INDEX idx_report_target_status (target_type, target_id, status),
    INDEX idx_report_status_created (status, created_at),
    CONSTRAINT fk_content_report_reporter FOREIGN KEY (reporter_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='게시글 · 댓글 신고';

CREATE TABLE IF NOT EXISTS problem_report (
    problem_report_id BIGINT       NOT NULL AUTO_INCREMENT,
    problem_id        BIGINT       NOT NULL COMMENT '신고된 문제 ID',
    reporter_id       BIGINT       NOT NULL COMMENT '신고한 회원 ID',
    reason            VARCHAR(500) NOT NULL COMMENT '오류 내용 (문제 · 정답 · 해설)',
    status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '처리 상태 (PENDING/RESOLVED/REJECTED)',
    handled_by        BIGINT       NULL     COMMENT '처리한 관리자 회원 ID (FK 없음)',
    handled_at        DATETIME     NULL     COMMENT '처리 시각',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (problem_report_id),
    INDEX idx_problem_report_problem (problem_id, status),
    INDEX idx_problem_report_status (status, created_at),
    INDEX idx_problem_report_reporter (reporter_id, problem_id, status),
    CONSTRAINT fk_problem_report_problem FOREIGN KEY (problem_id)
        REFERENCES math_problems (problem_id) ON DELETE CASCADE,
    CONSTRAINT fk_problem_report_reporter FOREIGN KEY (reporter_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='문제 오류 신고';

ALTER TABLE math_problems
    ADD COLUMN is_active TINYINT(1) NOT NULL DEFAULT 1 COMMENT '활성 여부 (0: 관리자가 비활성화, 출제 · 목록에서 제외)' AFTER concept_id;
-- ============================================================================
