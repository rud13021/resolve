-- ============================================================================
-- 006. 학습 습관 챌린지 (F1312 ~ F1313): 목표 유형 · 공식 챌린지 · 진행 원장
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영)
--   mysql --default-character-set=utf8mb4 -uroot -p resolve_db < docs/migrations/006_challenge.sql
-- 여러 번 실행해도 안전합니다. (없는 컬럼 · 인덱스 · 제약만 추가, 데이터 이관은 조건부)
-- ============================================================================
USE resolve_db;

-- 공통: 조건이 참이면 @ddl 을 실행한다
DROP PROCEDURE IF EXISTS resolve_006_exec;
DELIMITER //
CREATE PROCEDURE resolve_006_exec(IN need TINYINT, IN ddl TEXT)
BEGIN
    IF need = 1 THEN
        SET @ddl = ddl;
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

-- 1) challenge 컬럼
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND COLUMN_NAME = 'goal_type'),
    'ALTER TABLE challenge ADD COLUMN goal_type VARCHAR(20) NOT NULL DEFAULT ''SOLVE_COUNT''
       COMMENT ''목표 유형 (SOLVE_COUNT/CORRECT_COUNT/STUDY_DAYS/WRONG_RESOLVE)'' AFTER category');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND COLUMN_NAME = 'daily_min'),
    'ALTER TABLE challenge ADD COLUMN daily_min INT NULL
       COMMENT ''STUDY_DAYS 하루 인정 기준 (서로 다른 문제 수, 다른 유형은 NULL)'' AFTER target_count');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND COLUMN_NAME = 'max_participants'),
    'ALTER TABLE challenge ADD COLUMN max_participants INT NULL
       COMMENT ''정원 (NULL: 제한 없음)'' AFTER daily_min');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND COLUMN_NAME = 'is_official'),
    'ALTER TABLE challenge ADD COLUMN is_official TINYINT(1) NOT NULL DEFAULT 0
       COMMENT ''공식 챌린지 여부 (1: 목록 상단 고정)'' AFTER end_date');

-- 2) challenge 데이터 이관 (조건부라 재실행해도 결과가 같다)
UPDATE challenge SET goal_type = 'WRONG_RESOLVE', category = '전체' WHERE category = '오답격파';
UPDATE challenge SET category = '전체' WHERE category IS NULL OR TRIM(category) = '';
UPDATE challenge SET daily_min = 1 WHERE goal_type = 'STUDY_DAYS' AND daily_min IS NULL;
ALTER TABLE challenge
    MODIFY COLUMN category VARCHAR(50) NOT NULL DEFAULT '전체'
        COMMENT '대상 영역 (전체 또는 math_problems.category 값, 영역 필터 전용)';

-- 3) challenge 인덱스 · CHECK
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND INDEX_NAME = 'idx_challenge_list'),
    'ALTER TABLE challenge ADD INDEX idx_challenge_list (is_official, end_date, start_date)');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.TABLE_CONSTRAINTS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND CONSTRAINT_NAME = 'chk_challenge_goal_type'),
    'ALTER TABLE challenge ADD CONSTRAINT chk_challenge_goal_type
       CHECK (goal_type IN (''SOLVE_COUNT'',''CORRECT_COUNT'',''STUDY_DAYS'',''WRONG_RESOLVE''))');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.TABLE_CONSTRAINTS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND CONSTRAINT_NAME = 'chk_challenge_target'),
    'ALTER TABLE challenge ADD CONSTRAINT chk_challenge_target CHECK (target_count > 0)');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.TABLE_CONSTRAINTS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND CONSTRAINT_NAME = 'chk_challenge_period'),
    'ALTER TABLE challenge ADD CONSTRAINT chk_challenge_period CHECK (end_date >= start_date)');

-- 4) challenge_participant 컬럼 (counting_since 는 NULL 로 추가 → 채움 → NOT NULL)
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND COLUMN_NAME = 'counting_since'),
    'ALTER TABLE challenge_participant ADD COLUMN counting_since DATETIME NULL
       COMMENT ''집계 시작 시각 (참여 · 재참여 시각)'' AFTER joined_at');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND COLUMN_NAME = 'completed_at'),
    'ALTER TABLE challenge_participant ADD COLUMN completed_at DATETIME NULL
       COMMENT ''목표 도달 시각 (COMPLETED 일 때만)'' AFTER counting_since');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND COLUMN_NAME = 'dropped_at'),
    'ALTER TABLE challenge_participant ADD COLUMN dropped_at DATETIME NULL
       COMMENT ''참여 취소 시각 (DROPPED 일 때만)'' AFTER completed_at');
UPDATE challenge_participant SET counting_since = joined_at WHERE counting_since IS NULL;
ALTER TABLE challenge_participant
    MODIFY COLUMN counting_since DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        COMMENT '집계 시작 시각 (참여 · 재참여 시각)';
-- 기존 COMPLETED 행은 완료 시각을 알 수 없으므로 참여 시각으로 근사한다
UPDATE challenge_participant SET completed_at = joined_at WHERE status = 'COMPLETED' AND completed_at IS NULL;
UPDATE challenge_participant SET dropped_at  = joined_at WHERE status = 'DROPPED'   AND dropped_at  IS NULL;

-- 5) challenge_participant 인덱스 교체 (member_id 로 시작하는 인덱스를 먼저 만든 뒤 옛 인덱스를 지운다: FK 가 인덱스를 요구)
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND INDEX_NAME = 'idx_cp_member_status'),
    'ALTER TABLE challenge_participant ADD INDEX idx_cp_member_status (member_id, status)');
CALL resolve_006_exec(
    (SELECT COUNT(*) > 0 FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND INDEX_NAME = 'idx_cp_member'),
    'ALTER TABLE challenge_participant DROP INDEX idx_cp_member');

-- 6) 진행 원장
CREATE TABLE IF NOT EXISTS challenge_progress_log (
    progress_id      BIGINT      NOT NULL AUTO_INCREMENT,
    participant_id   BIGINT      NOT NULL COMMENT '참여 ID',
    unit_key         VARCHAR(40) NOT NULL COMMENT '중복 방지 단위 (P:문제ID / D:yyyy-MM-dd / W:detailID / L:n 레거시)',
    activity_date    DATE        NULL     COMMENT '인정된 활동 날짜(KST). 레거시 행은 NULL',
    source_detail_id BIGINT      NULL     COMMENT '인정 근거 풀이 ID (이력용, FK 없음)',
    counted_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '반영 시각',
    PRIMARY KEY (progress_id),
    UNIQUE KEY uk_progress_unit (participant_id, unit_key),
    INDEX idx_progress_activity (participant_id, activity_date),
    CONSTRAINT fk_progress_participant FOREIGN KEY (participant_id)
        REFERENCES challenge_participant (participant_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='챌린지 진행 원장 (인정 단위 1건 = 1행, 중복 방지)';

-- 7) 레거시 진행도 보존: 원장이 없는 기존 current_count 만큼 'L:n' 기준 행을 넣는다 (§5-7)
--    INSERT IGNORE + 유니크 키라 재실행해도 늘지 않는다.
INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id, counted_at)
WITH RECURSIVE seq (n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 1000   -- cte_max_recursion_depth 기본값(1000) 안
)
SELECT cp.participant_id, CONCAT('L:', seq.n), NULL, NULL, cp.joined_at
FROM challenge_participant cp
JOIN seq ON seq.n <= cp.current_count
WHERE NOT EXISTS (SELECT 1 FROM challenge_progress_log l
                  WHERE l.participant_id = cp.participant_id AND l.unit_key NOT LIKE 'L:%');

-- 8) 저장 값 정규화 (목표 초과 · 달성률 · 완료 상태 맞추기)
UPDATE challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
SET cp.current_count = LEAST(cp.current_count, c.target_count);
UPDATE challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
SET cp.progress_rate = ROUND(LEAST(cp.current_count, c.target_count) * 100 / c.target_count, 2);
-- (다중 테이블 UPDATE 는 SET 순서를 보장하지 않으므로 문장을 나눴다: P5)

DROP PROCEDURE IF EXISTS resolve_006_exec;
