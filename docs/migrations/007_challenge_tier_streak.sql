-- ============================================================================
-- 007. 챌린지 확장: 등급 · 연속 기록 (설계 §14)
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영)
--   mysql --default-character-set=utf8mb4 -uroot -p resolve_db < docs/migrations/007_challenge_tier_streak.sql
-- 여러 번 실행해도 안전합니다. (없는 테이블 · 다른 CHECK 만 바꾸고, 등급 이관은 INSERT IGNORE)
-- 006 이 먼저 적용되어 있어야 합니다.
-- ============================================================================
USE resolve_db;

-- 공통: 조건이 참이면 ddl 을 실행한다
DROP PROCEDURE IF EXISTS resolve_007_exec;
DELIMITER //
CREATE PROCEDURE resolve_007_exec(IN need TINYINT, IN ddl TEXT)
BEGIN
    IF need = 1 THEN
        SET @ddl = ddl;
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

-- 1) 목표 유형에 STREAK_SOLVE (N일 연속 문제 풀기) 추가 (§14-4)
--    CHECK 에 STREAK_SOLVE 가 없을 때만 지우고, 없으면 다시 만든다.
CALL resolve_007_exec(
    (SELECT COUNT(*) > 0 FROM information_schema.CHECK_CONSTRAINTS
      WHERE CONSTRAINT_SCHEMA = DATABASE() AND CONSTRAINT_NAME = 'chk_challenge_goal_type'
        AND CHECK_CLAUSE NOT LIKE '%STREAK_SOLVE%'),
    'ALTER TABLE challenge DROP CHECK chk_challenge_goal_type');
CALL resolve_007_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.TABLE_CONSTRAINTS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND CONSTRAINT_NAME = 'chk_challenge_goal_type'),
    'ALTER TABLE challenge ADD CONSTRAINT chk_challenge_goal_type
       CHECK (goal_type IN (''SOLVE_COUNT'',''CORRECT_COUNT'',''STUDY_DAYS'',''WRONG_RESOLVE'',''STREAK_SOLVE''))');
ALTER TABLE challenge
    MODIFY COLUMN goal_type VARCHAR(20) NOT NULL DEFAULT 'SOLVE_COUNT'
        COMMENT '목표 유형 (SOLVE_COUNT/CORRECT_COUNT/STUDY_DAYS/WRONG_RESOLVE/STREAK_SOLVE)';
ALTER TABLE challenge
    MODIFY COLUMN daily_min INT NULL
        COMMENT 'STUDY_DAYS · STREAK_SOLVE 하루 인정 기준 (서로 다른 문제 수, 다른 유형은 NULL)';

-- 2) 등급 도달 기록 (§14-3): 단계당 1행, 처음 닿은 시각. reached_at NULL = 007 이관분 (시각 모름)
CREATE TABLE IF NOT EXISTS challenge_tier_log (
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

-- 3) 기존 참여의 등급 이관 (§14-3): 지금 current_count 로 이미 지난 단계를 reached_at NULL 로 채운다.
--    기준값 = GREATEST(1, CEIL(target × 비율)), 다음 단계와 기준값이 같으면 높은 단계만 (ChallengeTier.thresholds 와 같음).
--    INSERT IGNORE + 유니크 키라 재실행해도 늘지 않는다. 훅 · 알림은 부르지 않는다 (SQL 이므로).
INSERT IGNORE INTO challenge_tier_log (participant_id, tier, reached_at)
SELECT cp.participant_id, t.tier, NULL
FROM challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
JOIN (SELECT 'BRONZE' AS tier, 25 AS pct, 50 AS next_pct
      UNION ALL SELECT 'SILVER', 50, 75
      UNION ALL SELECT 'GOLD', 75, 100
      UNION ALL SELECT 'MASTER', 100, NULL) t
WHERE cp.current_count >= GREATEST(1, CEIL(c.target_count * t.pct / 100))
  AND (t.next_pct IS NULL
       OR GREATEST(1, CEIL(c.target_count * t.next_pct / 100)) <> GREATEST(1, CEIL(c.target_count * t.pct / 100)));

DROP PROCEDURE IF EXISTS resolve_007_exec;
