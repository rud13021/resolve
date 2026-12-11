-- ============================================================================
-- 005. 토스페이먼츠 결제 · 멤버십(PRO) · AI 일일 무료 쿼터/크레딧
-- - 기존 member 테이블을 건드리지 않고 독립 테이블 2개로 분리 (팀원 충돌 제로)
-- - 실행: MySQL Workbench에서 전체 실행 또는
--         mysql -uroot -p resolve_db < docs/migrations/005_payment.sql
-- ============================================================================
USE resolve_db;

-- 1. 회원별 멤버십 · 일일 무료 AI 사용량 · 충전 크레딧
CREATE TABLE IF NOT EXISTS member_membership (
    member_id        BIGINT      NOT NULL COMMENT '회원 ID (PK, FK)',
    plan_type        VARCHAR(20) NOT NULL DEFAULT 'FREE' COMMENT '현재 플랜 (FREE / PRO)',
    pro_expires_at   DATETIME    NULL     COMMENT 'PRO 패스 만료 시각 (KST 기준)',
    ai_credits       INT         NOT NULL DEFAULT 0 COMMENT '보유 AI 크레딧 (일일 무료 5회 소진 후 차감)',
    daily_free_used  INT         NOT NULL DEFAULT 0 COMMENT '오늘 사용한 무료 AI 횟수',
    daily_usage_date DATE        NULL     COMMENT '일일 무료 카운트 기준 날짜 (KST)',
    created_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (member_id),
    CONSTRAINT fk_membership_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='회원별 멤버십(PRO)·AI 쿼터 및 충전 크레딧';

-- 2. 토스페이먼츠 결제 주문 · 승인 · 취소 이력
CREATE TABLE IF NOT EXISTS payment_order (
    payment_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '결제 PK',
    order_id       VARCHAR(64)  NOT NULL COMMENT '토스 주문번호 (6~64자, UNIQUE)',
    member_id      BIGINT       NOT NULL COMMENT '결제 회원 ID (FK)',
    payment_key    VARCHAR(200) NULL     COMMENT '토스페이먼츠 paymentKey (승인 후 저장)',
    plan_code      VARCHAR(30)  NOT NULL COMMENT '상품 코드 (PASS_7D/PRO_30D/PRO_90D/CREDIT_15/CREDIT_50)',
    order_name     VARCHAR(100) NOT NULL COMMENT '주문명',
    amount         INT          NOT NULL COMMENT '서버 검증 결제 금액 (원)',
    granted_days   INT          NOT NULL DEFAULT 0 COMMENT '지급된 PRO 일수 (취소 회수용)',
    granted_credit INT          NOT NULL DEFAULT 0 COMMENT '지급된 AI 크레딧 수 (취소 회수용)',
    status         VARCHAR(20)  NOT NULL DEFAULT 'READY' COMMENT '상태 (READY/DONE/CANCELED/FAILED)',
    method         VARCHAR(50)  NULL     COMMENT '결제 수단 (카드/간편결제 등)',
    receipt_url    VARCHAR(500) NULL     COMMENT '토스 매출전표 URL',
    cancel_reason  VARCHAR(200) NULL     COMMENT '결제 취소 사유',
    approved_at    DATETIME     NULL     COMMENT '결제 승인 시각',
    canceled_at    DATETIME     NULL     COMMENT '결제 취소 시각',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (payment_id),
    UNIQUE KEY uk_payment_order_id (order_id),
    UNIQUE KEY uk_payment_key (payment_key),
    INDEX idx_payment_member_created (member_id, created_at DESC),
    CONSTRAINT fk_payment_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='토스페이먼츠 결제 주문 및 승인·환불 이력';