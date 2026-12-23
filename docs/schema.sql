-- ============================================================================
-- Re:Solve : 개념 역추적·AI 첨삭 수학 성장 플랫폼
-- Target DBMS : MySQL 8.4 (utf8mb4 / InnoDB)
-- 신규 DB 일괄 구축용 통합 DDL (migrations 001 ~ 012 전체 반영)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS resolve_db
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE resolve_db;

SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS banned_word;
DROP TABLE IF EXISTS site_notice;
DROP TABLE IF EXISTS admin_action_log;
DROP TABLE IF EXISTS ai_call_log;
DROP TABLE IF EXISTS problem_report;
DROP TABLE IF EXISTS report;
DROP TABLE IF EXISTS payment_order;
DROP TABLE IF EXISTS member_membership;
DROP TABLE IF EXISTS ai_weekly_report;
DROP TABLE IF EXISTS ai_coaching_log;
DROP TABLE IF EXISTS community_image;
DROP TABLE IF EXISTS comment;
DROP TABLE IF EXISTS board_like;
DROP TABLE IF EXISTS board;
DROP TABLE IF EXISTS challenge_tier_log;
DROP TABLE IF EXISTS challenge_progress_log;
DROP TABLE IF EXISTS challenge_participant;
DROP TABLE IF EXISTS challenge;
DROP TABLE IF EXISTS study_log_detail;
DROP TABLE IF EXISTS study_log;
DROP TABLE IF EXISTS member_follow;
DROP TABLE IF EXISTS email_verification;
DROP TABLE IF EXISTS member;
DROP TABLE IF EXISTS math_problems;
DROP TABLE IF EXISTS math_concept_edges;
DROP TABLE IF EXISTS math_concepts;

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- 1. 수학 지식 그래프 & 문제 은행 (Master Data)
-- ============================================================================

-- 1-1. 초·중·고 수학 개념 사전 (math_concepts.csv: 1,631건)
CREATE TABLE math_concepts (
    concept_id  INT          NOT NULL COMMENT '개념 고유 ID (AI Hub 원본 PK)',
    name        VARCHAR(150) NOT NULL COMMENT '개념명',
    semester    VARCHAR(30)  NOT NULL COMMENT '학제-학년-학기 (예: 고등-수1-전체, 중등-중2-1학기)',
    description TEXT         NULL     COMMENT '개념 설명 (LaTeX 포함)',
    chapter     VARCHAR(200) NULL     COMMENT '교육과정 단원 경로',
    PRIMARY KEY (concept_id),
    INDEX idx_concepts_semester (semester),
    INDEX idx_concepts_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='초·중·고 수학 개념 사전';

-- 1-2. 선수 ↔ 후속 개념 지식 그래프 (math_concept_edges.csv: 3,446건)
-- 주의: from_concept_id(상위/후속 개념) -> to_concept_id(하위/선수 개념)
CREATE TABLE math_concept_edges (
    edge_id         BIGINT NOT NULL AUTO_INCREMENT COMMENT '연결 고유 ID',
    from_concept_id INT    NOT NULL COMMENT '현재(상위/후속) 개념 ID',
    to_concept_id   INT    NOT NULL COMMENT '필요한 선수(하위/기초) 개념 ID',
    PRIMARY KEY (edge_id),
    UNIQUE KEY uk_concept_edge (from_concept_id, to_concept_id),
    INDEX idx_edge_to (to_concept_id),
    CONSTRAINT fk_edge_from FOREIGN KEY (from_concept_id)
        REFERENCES math_concepts (concept_id) ON DELETE CASCADE,
    CONSTRAINT fk_edge_to FOREIGN KEY (to_concept_id)
        REFERENCES math_concepts (concept_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='수학 개념 간 선수(to)-후속(from) 연결 그래프';

-- 1-3. 중·고·대학 통합 문제 은행 (CSV 적재 1,976건 -> clean_math_problems.sql v2.5 적용 1,918건)
CREATE TABLE math_problems (
    problem_id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '문제 내부 PK (REST API 및 FK 참조용)',
    problem_code         VARCHAR(50)  NOT NULL COMMENT '원본 문제 코드 (예: S3_중등_1_020035, KMMLU_...)',
    school               VARCHAR(20)  NOT NULL COMMENT '학교급 (중학교/고등학교/대학교)',
    grade                VARCHAR(30)  NOT NULL COMMENT '학년 (1학년~3학년, 2~3학년(심화), 전공기초 등)',
    semester             VARCHAR(20)  NOT NULL COMMENT '학기 (1학기/2학기/공통/전학기)',
    category             VARCHAR(50)  NOT NULL COMMENT '수학 영역 (수와 연산, 문자와 식, 함수, 기하, 확률과 통계 등)',
    problem_type         VARCHAR(10)  NOT NULL COMMENT '문항 유형 (객관식/주관식)',
    difficulty           VARCHAR(10)  NOT NULL COMMENT '난이도 (하/중/상)',
    achievement_standard VARCHAR(255) NOT NULL COMMENT '교육과정 성취기준',
    question_text        MEDIUMTEXT   NOT NULL COMMENT '문제 본문 (LaTeX 및 HTML table 포함)',
    choices              TEXT         NULL     COMMENT '객관식 보기 (주관식은 NULL)',
    answer               VARCHAR(255) NOT NULL COMMENT '표준화 정답 (객관식 ①~⑤, 주관식 숫자/수식)',
    solution             MEDIUMTEXT   NULL     COMMENT '모범 해설 (LaTeX 포함)',
    concept_id           INT          NOT NULL COMMENT '매핑된 핵심 개념 ID (FK)',
    is_active            TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '활성 여부 (0: 관리자가 비활성화, 출제 · 목록에서 제외. 010 마이그레이션)',
    PRIMARY KEY (problem_id),
    UNIQUE KEY uk_problem_code (problem_code),
    INDEX idx_problem_filter (school, grade, category, difficulty),
    INDEX idx_problem_concept (concept_id),
    CONSTRAINT fk_problem_concept FOREIGN KEY (concept_id)
        REFERENCES math_concepts (concept_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='중·고·대학 통합 수학 문제 은행';

-- ============================================================================
-- 2. 회원 관리 & 소셜 (F1306 ~ F1311)
-- ============================================================================

CREATE TABLE member (
    member_id        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회원 고유 ID',
    email            VARCHAR(100) NOT NULL COMMENT '로그인 이메일 (MEMBER_ID)',
    login_id         VARCHAR(20)  NULL     COMMENT '로그인 아이디 (영문 소문자 · 숫자 · 밑줄 4~20자). 소셜 가입 · 기존 회원은 NULL',
    password         VARCHAR(255) NULL     COMMENT 'BCrypt 암호화 비밀번호 (소셜 가입 회원은 NULL)',
    provider         VARCHAR(20)  NOT NULL DEFAULT 'LOCAL' COMMENT '가입 방식 (LOCAL/GOOGLE)',
    provider_id      VARCHAR(255) NULL     COMMENT '소셜 계정 고유 ID (Google sub). LOCAL 은 NULL',
    name             VARCHAR(50)  NOT NULL COMMENT '실명',
    nickname         VARCHAR(50)  NOT NULL COMMENT '닉네임',
    school_level     VARCHAR(20)  NOT NULL DEFAULT '고등학교' COMMENT '학교급 (중학교/고등학교/대학교)',
    grade            VARCHAR(30)  NULL     COMMENT '학년',
    target_level     VARCHAR(100) NULL     COMMENT '학습 목표 (예: 내신 1등급, 미적분 기초 정복)',
    daily_goal_count INT          NOT NULL DEFAULT 5 COMMENT '일일 목표 풀이 문항 수',
    role             VARCHAR(20)  NOT NULL DEFAULT 'ROLE_USER' COMMENT '권한 (ROLE_USER/ROLE_ADMIN)',
    status           VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT '계정 상태 (ACTIVE/INACTIVE/SUSPENDED)',
    suspended_reason VARCHAR(200) NULL     COMMENT '정지 사유 (정지 중일 때만)',
    suspended_at     DATETIME     NULL     COMMENT '정지 시각 (정지 중일 때만)',
    suspended_by     BIGINT       NULL     COMMENT '정지 처리한 관리자 회원 ID (FK 없음, 정지 중일 때만)',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (member_id),
    UNIQUE KEY uk_member_email (email),
    UNIQUE KEY uk_member_login_id (login_id),
    UNIQUE KEY uk_member_nickname (nickname),
    UNIQUE KEY uk_member_provider (provider, provider_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='회원 정보';

CREATE TABLE email_verification (
    verification_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '인증번호 발급 ID',
    email           VARCHAR(100) NOT NULL COMMENT '인증번호를 보낸 이메일',
    purpose         VARCHAR(20)  NOT NULL COMMENT '용도 (SIGNUP: 회원가입 / RESTORE: 탈퇴 계정 복구 / PASSWORD_RESET: 비밀번호 재설정)',
    code_hash       CHAR(64)     NOT NULL COMMENT '6자리 인증번호의 SHA-256 해시 (원문은 저장하지 않음)',
    attempt_count   INT          NOT NULL DEFAULT 0 COMMENT '틀린 횟수 (5회면 이 번호는 무효)',
    expires_at      DATETIME     NOT NULL COMMENT '만료 시각 (발급 후 5분)',
    verified_at     DATETIME     NULL     COMMENT '인증 완료 시각. 인증 전이면 NULL',
    created_at      DATETIME     NOT NULL COMMENT '발급 시각 (재발송 1분 제한에 사용)',
    PRIMARY KEY (verification_id),
    INDEX idx_email_verification_email (email, purpose, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='이메일 인증번호 (회원가입 · 탈퇴 계정 복구). 같은 이메일 · 용도는 가장 최근 1건만 유효';

CREATE TABLE member_follow (
    follow_id    BIGINT   NOT NULL AUTO_INCREMENT,
    follower_id  BIGINT   NOT NULL COMMENT '팔로우 하는 회원 ID',
    following_id BIGINT   NOT NULL COMMENT '팔로우 대상 회원 ID',
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (follow_id),
    UNIQUE KEY uk_follow_pair (follower_id, following_id),
    INDEX idx_follow_following (following_id),
    CONSTRAINT fk_follow_follower FOREIGN KEY (follower_id)
        REFERENCES member (member_id) ON DELETE CASCADE,
    CONSTRAINT fk_follow_following FOREIGN KEY (following_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='회원 팔로우/팔로잉';

-- ============================================================================
-- 3. 일일 학습 기록, 문제 풀이 & 오답노트 (F1301 ~ F1305)
-- ============================================================================

CREATE TABLE study_log (
    log_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '일일 학습 기록 ID',
    member_id  BIGINT       NOT NULL COMMENT '작성 회원 ID',
    study_date DATE         NOT NULL COMMENT '학습 일자',
    title      VARCHAR(150) NULL     COMMENT '학습 세션 제목 (예: 중3 이차방정식 집중 풀이)',
    memo       TEXT         NULL     COMMENT '일일 학습 회고 메모',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (log_id),
    INDEX idx_study_log_member_date (member_id, study_date),
    CONSTRAINT fk_study_log_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='일일 학습 세션 기록 (헤더)';

CREATE TABLE study_log_detail (
    detail_id        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '개별 문제 풀이 ID',
    log_id           BIGINT       NOT NULL COMMENT '소속 학습 세션 ID',
    member_id        BIGINT       NOT NULL COMMENT '풀이 회원 ID (대시보드/오답노트 조회 최적화)',
    problem_id       BIGINT       NOT NULL COMMENT '풀이한 문제 ID',
    submitted_answer VARCHAR(255) NULL     COMMENT '사용자가 제출한 답안',
    is_correct       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '정답 여부 (1:정답, 0:오답)',
    is_wrong_note    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '오답노트 등록 여부 (1:등록, 0:미등록)',
    is_resolved      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '오답 재풀이 극복 완료 여부',
    wrong_reason     VARCHAR(50)  NULL     COMMENT '오답 원인 태그 (개념부족/계산실수/문제오독/시간부족)',
    wrong_memo       TEXT         NULL     COMMENT '오답노트 개인 메모',
    solved_seconds   INT          NULL     COMMENT '풀이 소요 시간(초)',
    solved_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (detail_id),
    INDEX idx_detail_log (log_id),
    INDEX idx_detail_member_wrong (member_id, is_wrong_note, is_resolved),
    INDEX idx_detail_member_solved (member_id, solved_at),
    INDEX idx_detail_problem (problem_id),
    CONSTRAINT fk_detail_log FOREIGN KEY (log_id)
        REFERENCES study_log (log_id) ON DELETE CASCADE,
    CONSTRAINT fk_detail_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE,
    CONSTRAINT fk_detail_problem FOREIGN KEY (problem_id)
        REFERENCES math_problems (problem_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='문제별 풀이 내역 및 오답노트 상세';

-- ============================================================================
-- 4. 학습 습관 챌린지 (F1312 ~ F1313)
-- ============================================================================

CREATE TABLE challenge (
    challenge_id     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '챌린지 ID',
    creator_id       BIGINT       NOT NULL COMMENT '개설자 회원 ID',
    title            VARCHAR(150) NOT NULL COMMENT '챌린지명',
    description      TEXT         NULL     COMMENT '챌린지 설명 및 규칙',
    category         VARCHAR(50)  NOT NULL DEFAULT '전체' COMMENT '대상 영역 (전체 또는 math_problems.category 값, 영역 필터 전용)',
    goal_type        VARCHAR(20)  NOT NULL DEFAULT 'SOLVE_COUNT' COMMENT '목표 유형 (SOLVE_COUNT/CORRECT_COUNT/STUDY_DAYS/WRONG_RESOLVE/STREAK_SOLVE)',
    target_count     INT          NOT NULL COMMENT '목표 수치 (서로 다른 문제 수 / 정답 문제 수 / 인정 일수 / 극복 오답 수)',
    daily_min        INT          NULL     COMMENT 'STUDY_DAYS · STREAK_SOLVE 하루 인정 기준 (서로 다른 문제 수, 다른 유형은 NULL)',
    max_participants INT          NULL     COMMENT '정원 (NULL: 제한 없음)',
    image_url        VARCHAR(500) NULL     COMMENT '챌린지 배너 이미지 URL',
    start_date       DATE         NOT NULL COMMENT '시작일',
    end_date         DATE         NOT NULL COMMENT '종료일',
    is_official      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '공식 챌린지 여부 (1: 목록 상단 고정)',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (challenge_id),
    INDEX idx_challenge_dates (start_date, end_date),
    INDEX idx_challenge_list (is_official, end_date, start_date),
    CONSTRAINT chk_challenge_goal_type CHECK (goal_type IN ('SOLVE_COUNT','CORRECT_COUNT','STUDY_DAYS','WRONG_RESOLVE','STREAK_SOLVE')),
    CONSTRAINT chk_challenge_target CHECK (target_count > 0),
    CONSTRAINT chk_challenge_period CHECK (end_date >= start_date),
    CONSTRAINT fk_challenge_creator FOREIGN KEY (creator_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='학습 챌린지 정보';

CREATE TABLE challenge_participant (
    participant_id BIGINT       NOT NULL AUTO_INCREMENT,
    challenge_id   BIGINT       NOT NULL,
    member_id      BIGINT       NOT NULL,
    current_count  INT          NOT NULL DEFAULT 0 COMMENT '현재 달성 수치',
    progress_rate  DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '달성률 (0.00 ~ 100.00)',
    status         VARCHAR(20)  NOT NULL DEFAULT 'IN_PROGRESS' COMMENT '상태 (IN_PROGRESS/COMPLETED/DROPPED)',
    joined_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '최초 참여 시각',
    counting_since DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '집계 시작 시각 (참여 · 재참여 시각)',
    completed_at   DATETIME     NULL     COMMENT '목표 도달 시각 (COMPLETED 일 때만)',
    dropped_at     DATETIME     NULL     COMMENT '참여 취소 시각 (DROPPED 일 때만)',
    PRIMARY KEY (participant_id),
    UNIQUE KEY uk_challenge_member (challenge_id, member_id),
    INDEX idx_cp_member_status (member_id, status),
    CONSTRAINT fk_cp_challenge FOREIGN KEY (challenge_id)
        REFERENCES challenge (challenge_id) ON DELETE CASCADE,
    CONSTRAINT fk_cp_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='챌린지 참여 및 달성도';

CREATE TABLE challenge_progress_log (
    progress_id      BIGINT      NOT NULL AUTO_INCREMENT,
    participant_id   BIGINT      NOT NULL COMMENT '참여 ID',
    unit_key         VARCHAR(40) NOT NULL COMMENT '중복 방지 단위 (P:문제ID / D:yyyy-MM-dd / W:detailID / L:n 레거시)',
    activity_date    DATE        NULL     COMMENT '인정된 활동 날짜(KST). 출석 캘린더용. 레거시 행은 NULL',
    source_detail_id BIGINT      NULL     COMMENT '인정 근거 풀이 ID (이력용, FK 없음)',
    counted_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '반영 시각',
    PRIMARY KEY (progress_id),
    UNIQUE KEY uk_progress_unit (participant_id, unit_key),
    INDEX idx_progress_activity (participant_id, activity_date),
    CONSTRAINT fk_progress_participant FOREIGN KEY (participant_id)
        REFERENCES challenge_participant (participant_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='챌린지 진행 원장 (인정 단위 1건 = 1행, 중복 방지)';

CREATE TABLE challenge_tier_log (
    tier_log_id    BIGINT      NOT NULL AUTO_INCREMENT,
    participant_id BIGINT      NOT NULL COMMENT '참여 ID',
    tier           VARCHAR(10) NOT NULL COMMENT '등급 (BRONZE/SILVER/GOLD/MASTER)',
    reached_at     DATETIME    NULL     COMMENT '처음 닿은 시각 (KST). NULL 이면 007 이관분',
    PRIMARY KEY (tier_log_id),
    UNIQUE KEY uk_tier_log (participant_id, tier),
    CONSTRAINT chk_tier_log_tier CHECK (tier IN ('BRONZE','SILVER','GOLD','MASTER')),
    CONSTRAINT fk_tier_log_participant FOREIGN KEY (participant_id)
        REFERENCES challenge_participant (participant_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='챌린지 등급 도달 기록 (단계당 1행, 알림 · 보상 훅 1회 보장)';

-- ============================================================================
-- 5. 수학 질문방 & 풀이 공유 커뮤니티 (F1314 ~ F1315)
-- ============================================================================

CREATE TABLE board (
    board_id   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '게시글 ID',
    member_id  BIGINT       NOT NULL COMMENT '작성자 ID',
    problem_id BIGINT       NULL     COMMENT '태그된 문제 ID (선택)',
    board_type VARCHAR(30)  NOT NULL COMMENT '게시판 유형 (QUESTION/SOLUTION/FREE)',
    title      VARCHAR(200) NOT NULL COMMENT '제목',
    content    MEDIUMTEXT   NOT NULL COMMENT '본문 (Markdown/LaTeX 지원)',
    view_count INT          NOT NULL DEFAULT 0 COMMENT '조회수',
    is_hidden  TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '관리자 숨김 여부 (1: 숨김)',
    is_notice  TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '공지 여부 (1: 목록 상단 고정)',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (board_id),
    INDEX idx_board_type_created (is_hidden, board_type, created_at DESC),
    INDEX idx_board_problem (problem_id),
    CONSTRAINT fk_board_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE,
    CONSTRAINT fk_board_problem FOREIGN KEY (problem_id)
        REFERENCES math_problems (problem_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='수학 질문방 및 풀이 공유 게시판';

CREATE TABLE comment (
    comment_id BIGINT   NOT NULL AUTO_INCREMENT COMMENT '댓글 ID',
    board_id   BIGINT   NOT NULL COMMENT '게시글 ID',
    member_id  BIGINT   NOT NULL COMMENT '작성자 ID',
    content    TEXT     NOT NULL COMMENT '댓글 내용',
    is_hidden  TINYINT(1) NOT NULL DEFAULT 0 COMMENT '관리자 숨김 여부 (1: 숨김)',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (comment_id),
    INDEX idx_comment_board (board_id, created_at),
    CONSTRAINT fk_comment_board FOREIGN KEY (board_id)
        REFERENCES board (board_id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='게시글 댓글';

-- 게시글 좋아요 (docs/migrations/008_board_like.sql)
-- 좋아요 수는 board 에 칸을 두지 않고 조회할 때 센다. 탈퇴(INACTIVE) 회원의 좋아요는 세지 않는다.
CREATE TABLE board_like (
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

-- 커뮤니티 글 · 댓글 이미지 (docs/migrations/009_community_image.sql)
-- - board_id · comment_id 는 둘 중 최대 하나만 채운다. (서비스에서 보장)
-- - status: TEMP(업로드만 됨 · 수정으로 빠짐) / ATTACHED(글 · 댓글에 연결됨). 정리 작업은 status_at 기준으로 지운다.
-- - 글 · 댓글이 지워지면 연결만 끊긴다(ON DELETE SET NULL). 실제 파일은 정리 작업이 기록과 함께 지운다.
CREATE TABLE community_image (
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

-- ============================================================================
-- 6. AI 심화 기능 로그 (F1316 ~ F1317: RAG 튜터, Vision 채점, 주간 리포트)
-- ============================================================================

CREATE TABLE ai_coaching_log (
    coaching_id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'AI 코칭/채점 로그 ID',
    member_id             BIGINT       NOT NULL COMMENT '대상 회원 ID',
    detail_id             BIGINT       NULL     COMMENT '연결된 풀이 상세 ID (선택)',
    problem_id            BIGINT       NOT NULL COMMENT '대상 문제 ID',
    coaching_type         VARCHAR(30)  NOT NULL COMMENT '유형 (RAG_TUTOR/VISION_GRADING)',
    handwriting_image_url VARCHAR(500) NULL     COMMENT 'Vision 채점 시 업로드된 손글씨 이미지 경로',
    ocr_extracted_text    TEXT         NULL     COMMENT 'Vision OCR 추출 풀이 수식',
    traced_concept_ids    JSON         NULL     COMMENT '역추적된 선수 개념 ID 배열 (예: [3249, 1442])',
    ai_feedback           MEDIUMTEXT   NOT NULL COMMENT 'AI 생성 단계별 코칭/첨삭 내용 (Markdown+LaTeX)',
    partial_score         INT          NULL     COMMENT 'Vision 풀이 과정 부분점수 (0~100)',
    created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (coaching_id),
    INDEX idx_ai_log_member (member_id, created_at DESC),
    INDEX idx_ai_log_detail (detail_id),
    CONSTRAINT fk_ai_log_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_log_detail FOREIGN KEY (detail_id)
        REFERENCES study_log_detail (detail_id) ON DELETE SET NULL,
    CONSTRAINT fk_ai_log_problem FOREIGN KEY (problem_id)
        REFERENCES math_problems (problem_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI 선수 개념 RAG 튜터 및 Vision 손글씨 채점 로그';

CREATE TABLE ai_weekly_report (
    report_id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '주간 리포트 ID',
    member_id         BIGINT      NOT NULL COMMENT '대상 회원 ID',
    week_start_date   DATE        NOT NULL COMMENT '분석 주간 시작일',
    week_end_date     DATE        NOT NULL COMMENT '분석 주간 종료일',
    weak_category     VARCHAR(50) NULL     COMMENT '주간 최취약 영역',
    root_concept_id   INT         NULL     COMMENT '반복 오답의 뿌리 선수 개념 ID',
    summary_json      JSON        NULL     COMMENT '영역별 정답률 및 풀이 수 스냅샷',
    ai_report_content MEDIUMTEXT  NOT NULL COMMENT 'AI 생성 주간 메타인지 리포트 및 학습 처방',
    created_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (report_id),
    UNIQUE KEY uk_weekly_member_range (member_id, week_start_date),
    CONSTRAINT fk_report_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE,
    CONSTRAINT fk_report_root_concept FOREIGN KEY (root_concept_id)
        REFERENCES math_concepts (concept_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI 주간 메타인지 학습 리포트';

-- ============================================================================
-- 7. 토스페이먼츠 결제 · 멤버십(PRO) · AI 일일 무료 쿼터/크레딧 (005_payment.sql)
-- ============================================================================

CREATE TABLE member_membership (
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

CREATE TABLE payment_order (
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

-- ============================================================================
-- 8. 관리자 페이지: 신고 · AI 호출 기록 · 활동 로그 · 서비스 공지 · 금칙어 (010 ~ 012)
-- 게시글 · 댓글 신고, 문제 오류 신고 (docs/migrations/010_report_problem_admin.sql)
-- report 는 대상 종류가 둘(BOARD/COMMENT)이라 대상 FK 가 없다. 같은 사람이 같은 대상을 두 번 신고할 수 없다.
-- problem_report 는 같은 사람이 같은 문제에 대기 중 신고를 하나만 둘 수 있다(서비스에서 확인).
-- ============================================================================
CREATE TABLE report (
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

CREATE TABLE problem_report (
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

-- ============================================================================
-- AI 호출 기록, 관리자 활동 로그 (docs/migrations/011_ai_call_admin_action_log.sql)
-- ai_call_log 는 FastAPI 호출마다 성공 · 실패를 남긴다(기록 실패는 사용자 요청에 영향 없음).
-- admin_action_log 는 관리자 변경 API 마다 같은 트랜잭션으로 남긴다. 두 테이블 모두 이력용이라 FK 가 없다.
-- ============================================================================
CREATE TABLE ai_call_log (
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

CREATE TABLE admin_action_log (
    log_id      BIGINT      NOT NULL AUTO_INCREMENT,
    admin_id    BIGINT      NOT NULL COMMENT '처리한 관리자 회원 ID (FK 없음, 관리자가 지워져도 기록은 남는다)',
    action_type VARCHAR(40) NOT NULL COMMENT '활동 종류 (MEMBER_SUSPEND, BOARD_HIDE, REPORT_RESOLVE, PROBLEM_UPDATE 등)',
    target_type VARCHAR(20) NOT NULL COMMENT '대상 종류 (MEMBER/BOARD/COMMENT/PROBLEM/PROBLEM_REPORT/CHALLENGE/SITE_NOTICE/BANNED_WORD)',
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

-- ============================================================
-- 관리자 4단계 (012): 서비스 공지 배너, 금칙어
-- ============================================================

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