-- 012. 관리자 4단계: 서비스 공지 배너, 금칙어 (F1334 · F1335)
-- 실행: mysql --default-character-set=utf8mb4 -uroot -p resolve_db < docs/migrations/012_site_notice_banned_word.sql
-- 새 테이블만 만든다. 기존 테이블 · 데이터는 바꾸지 않으며, 다시 실행해도 안전하다 (IF NOT EXISTS).
-- 두 테이블 모두 관리자 ID 에 FK 를 걸지 않는다. (관리자 계정이 지워져도 공지 · 금칙어는 남긴다)

USE resolve_db;

-- 일반 화면 상단에 띄우는 서비스 공지. starts_at <= 지금 < ends_at 인 공지만 공개 API 가 돌려준다.
CREATE TABLE IF NOT EXISTS site_notice (
    notice_id  BIGINT       NOT NULL AUTO_INCREMENT,
    message    VARCHAR(200) NOT NULL COMMENT '배너 문구 (일반 텍스트, HTML 아님)',
    level      VARCHAR(20)  NOT NULL DEFAULT 'INFO' COMMENT 'INFO / WARNING',
    starts_at  DATETIME     NOT NULL COMMENT '노출 시작 (KST)',
    ends_at    DATETIME     NOT NULL COMMENT '노출 끝 (KST, 이 시각부터 안 보임)',
    created_by BIGINT       NOT NULL COMMENT '작성한 관리자 ID',
    updated_by BIGINT       NULL COMMENT '마지막으로 고친 관리자 ID',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (notice_id),
    KEY idx_site_notice_period (starts_at, ends_at),
    CONSTRAINT chk_site_notice_level CHECK (level IN ('INFO', 'WARNING')),
    CONSTRAINT chk_site_notice_period CHECK (ends_at > starts_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='서비스 공지 배너';

-- 게시글 · 댓글 작성 · 수정 때 막는 단어. 비교는 대소문자 · 공백을 무시한 부분 일치.
-- word 는 utf8mb4_0900_ai_ci 라 대소문자만 다른 같은 단어는 UNIQUE 에 걸린다.
CREATE TABLE IF NOT EXISTS banned_word (
    word_id    BIGINT      NOT NULL AUTO_INCREMENT,
    word       VARCHAR(50) NOT NULL COMMENT '금칙어 (앞뒤 공백 제거, 2 ~ 50자)',
    created_by BIGINT      NOT NULL COMMENT '등록한 관리자 ID',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (word_id),
    UNIQUE KEY uk_banned_word (word)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='게시판 금칙어';
