-- ============================================================================
-- 002. 회원 로그인 아이디 추가
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영되어 있음)
--   mysql -uroot -p resolve_db < docs/migrations/002_member_login_id.sql
--
-- - login_id : 이메일 대신 로그인에 쓸 수 있는 아이디 (영문 소문자로 시작, 영문 소문자 · 숫자 · 밑줄 4~20자)
--              Google 로 가입한 회원과 이 변경 전에 가입한 회원은 NULL (이메일로 로그인)
--              UNIQUE 키는 NULL 을 여러 개 허용하므로 아이디가 없는 회원끼리는 충돌하지 않는다.
-- ============================================================================
USE resolve_db;

ALTER TABLE member
    ADD COLUMN login_id VARCHAR(20) NULL COMMENT '로그인 아이디 (영문 소문자 · 숫자 · 밑줄 4~20자). 소셜 가입 · 기존 회원은 NULL' AFTER email,
    ADD UNIQUE KEY uk_member_login_id (login_id);
