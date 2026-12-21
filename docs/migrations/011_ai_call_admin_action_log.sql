-- ============================================================================
-- 011. 관리자 3단계: AI 호출 기록, 관리자 활동 로그 (F1328 ~ F1331)
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영)
--   mysql --default-character-set=utf8mb4 -uroot -p resolve_db < docs/migrations/011_ai_call_admin_action_log.sql
--
-- - ai_call_log : Spring Boot 가 FastAPI(AI 서버)를 부를 때마다 성공 · 실패를 한 줄씩 남긴다.
--   ai_coaching_log 는 성공한 결과만 저장하고 모델 · 응답 시간 · 실패 정보가 없어서 따로 둔다.
--   기록에 실패해도 사용자 요청은 실패하지 않는다. member_id 는 통계용이라 FK 를 두지 않는다.
-- - admin_action_log : 관리자 변경 API(회원 정지 · 해제, 글 · 댓글 숨김 · 삭제, 공지, 신고 처리, 문제 수정 · 활성 전환,
--   문제 오류 신고 처리)마다 같은 트랜잭션으로 한 줄씩 남긴다. admin_id · target_id 는 이력용이라 FK 를 두지 않는다.
--
-- 새 테이블만 만들므로 기존 데이터는 바뀌지 않는다. 다시 실행해도 안전하다. (IF NOT EXISTS)
-- ============================================================================
USE resolve_db;

CREATE TABLE IF NOT EXISTS ai_call_log (
    call_id       BIGINT       NOT NULL AUTO_INCREMENT,
    member_id     BIGINT       NULL     COMMENT '호출한 회원 ID (FK 없음, 회원이 지워져도 통계는 남는다)',
    call_type     VARCHAR(30)  NOT NULL COMMENT '호출 유형 (RAG_TUTOR/VISION_GRADING/WEEKLY_REPORT)',
    used_model    VARCHAR(100) NULL     COMMENT 'FastAPI 가 돌려준 사용 모델 (예: gms/gpt-5.4-mini, gemini/gemini-flash-latest). 실패하면 NULL',
    success       TINYINT(1)   NOT NULL COMMENT '성공 여부 (1: 성공, 0: 실패)',
    latency_ms    INT          NOT NULL COMMENT 'Spring Boot 에서 잰 FastAPI 응답 시간(ms)',
    error_message VARCHAR(500) NULL     COMMENT '실패 요약 (HTTP 상태 · 예외 종류만. 요청 · 응답 본문은 담지 않는다)',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (call_id),
    INDEX idx_ai_call_created (created_at),
    INDEX idx_ai_call_type_created (call_type, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI 서버(FastAPI) 호출 기록 (성공 · 실패 모두, 관리자 AI 모니터링용)';

CREATE TABLE IF NOT EXISTS admin_action_log (
    log_id      BIGINT      NOT NULL AUTO_INCREMENT,
    admin_id    BIGINT      NOT NULL COMMENT '처리한 관리자 회원 ID (FK 없음, 관리자가 지워져도 기록은 남는다)',
    action_type VARCHAR(40) NOT NULL COMMENT '활동 종류 (MEMBER_SUSPEND, BOARD_HIDE, REPORT_RESOLVE, PROBLEM_UPDATE 등)',
    target_type VARCHAR(20) NOT NULL COMMENT '대상 종류 (MEMBER/BOARD/COMMENT/PROBLEM/PROBLEM_REPORT)',
    target_id   BIGINT      NOT NULL COMMENT '대상 ID (FK 없음, 대상이 지워져도 기록은 남는다)',
    detail      JSON        NULL     COMMENT '사유 · 변경 전후 요약 (글 · 댓글 본문, 문제 본문 원문은 담지 않는다)',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (log_id),
    INDEX idx_admin_log_created (created_at),
    INDEX idx_admin_log_admin (admin_id, created_at),
    INDEX idx_admin_log_action (action_type, created_at),
    INDEX idx_admin_log_target (target_type, target_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='관리자 활동 로그 (관리자 변경 API 마다 같은 트랜잭션으로 한 줄)';
