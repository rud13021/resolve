-- ============================================================================
-- 001. 회원 소셜(Google) 로그인 지원
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영되어 있음)
--   mysql -uroot -p resolve_db < docs/migrations/001_member_social_login.sql
--
-- - password    : Google 로 가입한 회원은 비밀번호가 없으므로 NULL 허용
-- - provider    : 가입 방식 (LOCAL = 이메일 · 비밀번호, GOOGLE = Google 계정)
-- - provider_id : 소셜 계정의 고유 ID (Google ID 토큰의 sub). LOCAL 은 NULL
-- ============================================================================
USE resolve_db;

ALTER TABLE member
    MODIFY COLUMN password VARCHAR(255) NULL COMMENT 'BCrypt 암호화 비밀번호 (소셜 가입 회원은 NULL)',
    ADD COLUMN provider    VARCHAR(20)  NOT NULL DEFAULT 'LOCAL' COMMENT '가입 방식 (LOCAL/GOOGLE)' AFTER password,
    ADD COLUMN provider_id VARCHAR(255) NULL COMMENT '소셜 계정 고유 ID (Google sub). LOCAL 은 NULL' AFTER provider,
    ADD UNIQUE KEY uk_member_provider (provider, provider_id);
