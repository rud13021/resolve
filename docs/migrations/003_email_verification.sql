-- ============================================================================
-- 003. 이메일 인증번호 테이블 추가
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영되어 있음)
--   mysql -uroot -p resolve_db < docs/migrations/003_email_verification.sql
--
-- 회원가입(SIGNUP)과 탈퇴 계정 복구(RESTORE) 때 메일로 보내는 6자리 인증번호를 저장한다.
-- - 인증번호 원문은 저장하지 않고 SHA-256 해시만 저장한다.
-- - 유효 시간 5분, 5회 틀리면 무효, 같은 이메일 · 용도로는 1분에 한 번만 보낸다.
-- - 기존 회원 데이터는 바꾸지 않는다. (이미 가입한 회원은 인증 없이 그대로 사용)
-- ============================================================================
USE resolve_db;

CREATE TABLE email_verification (
    verification_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '인증번호 발급 ID',
    email           VARCHAR(100) NOT NULL COMMENT '인증번호를 보낸 이메일',
    purpose         VARCHAR(20) NOT NULL COMMENT '용도 (SIGNUP: 회원가입 / RESTORE: 탈퇴 계정 복구)',
    code_hash       CHAR(64)    NOT NULL COMMENT '6자리 인증번호의 SHA-256 해시 (원문은 저장하지 않음)',
    attempt_count   INT         NOT NULL DEFAULT 0 COMMENT '틀린 횟수 (5회면 이 번호는 무효)',
    expires_at      DATETIME    NOT NULL COMMENT '만료 시각 (발급 후 5분)',
    verified_at     DATETIME    NULL     COMMENT '인증 완료 시각. 인증 전이면 NULL',
    created_at      DATETIME    NOT NULL COMMENT '발급 시각 (재발송 1분 제한에 사용)',
    PRIMARY KEY (verification_id),
    INDEX idx_email_verification_email (email, purpose, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='이메일 인증번호 (회원가입 · 탈퇴 계정 복구). 같은 이메일 · 용도는 가장 최근 1건만 유효';
