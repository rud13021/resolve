-- ============================================================================
-- Re:Solve 최종 발표 킬러 라이브 시연 상태 세팅 SQL (MySQL 8.4)
-- 사용법: 아래 @demo_member_id 를 실제 시연 로그인 계정의 member_id 로 변경 후 실행
-- ============================================================================
USE resolve_db;
SET SQL_SAFE_UPDATES = 0;

-- 0) 시연 계정 ID 지정 (예: SELECT member_id, email, nickname FROM member; 로 확인)
SET @demo_member_id = 1;
SET @today_kst = CURDATE();

-- 1) [Scene 2~3용] AI 멤버십을 FREE · 오늘 무료 4/5회 사용 · 크레딧 0 상태로 세팅
--    -> 시연에서 Vision 채점 1회 성공(5/5 소진) -> 직후 AI 튜터 클릭 시 402 업그레이드 모달 팝업 -> 토스 PRO 결제 시연!
INSERT INTO member_membership (member_id, plan_type, pro_expires_at, ai_credits, daily_free_used, daily_usage_date)
VALUES (@demo_member_id, 'FREE', NULL, 0, 4, @today_kst)
ON DUPLICATE KEY UPDATE
    plan_type = 'FREE',
    pro_expires_at = NULL,
    ai_credits = 0,
    daily_free_used = 4,
    daily_usage_date = @today_kst;

-- 2) [Scene 4용] 공식 4문제 챌린지 생성(또는 갱신) 및 시연 계정 3/4 (GOLD 직전/달성 -> 1문제 풀면 즉시 완주 + 크레딧 +2!)
INSERT INTO challenge (
    challenge_id, creator_id, title, description, category, goal_type,
    target_count, daily_min, max_participants, image_url, start_date, end_date, is_official
)
VALUES (
    900, @demo_member_id,
    '[공식] 오늘의 수학 4문제 챌린지',
    '서로 다른 수학 문제 4문항을 풀면 공식 챌린지 완주 및 AI 크레딧 +2 보상이 즉시 지급됩니다!',
    '전체', 'SOLVE_COUNT', 4, NULL, NULL, NULL,
    DATE_SUB(@today_kst, INTERVAL 1 DAY),
    DATE_ADD(@today_kst, INTERVAL 14 DAY),
    1
)
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    target_count = 4,
    start_date = VALUES(start_date),
    end_date = VALUES(end_date),
    is_official = 1;

-- 기존 시연 참여 초기화 후 3/4 (75%, GOLD 도달 완료 상태 -> 다음 1문제 제출 시 MASTER 완주 & +2 크레딧!)
DELETE FROM challenge_participant
WHERE challenge_id = 900 AND member_id = @demo_member_id;

INSERT INTO challenge_participant (
    challenge_id, member_id, current_count, progress_rate, status,
    joined_at, counting_since, completed_at, dropped_at
)
VALUES (
    900, @demo_member_id, 3, 75.00, 'IN_PROGRESS',
    DATE_SUB(NOW(), INTERVAL 1 DAY),
    DATE_SUB(NOW(), INTERVAL 1 DAY),
    NULL, NULL
);

SET @demo_pid = LAST_INSERT_ID();

-- 원장 3건(시연 때 풀 문제 ID와 겹치지 않도록 레거시 키 L:1~3 사용) + 기존 등급(BRONZE/SILVER/GOLD) 기록
INSERT INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id)
VALUES
    (@demo_pid, 'L:1', DATE_SUB(@today_kst, INTERVAL 1 DAY), NULL),
    (@demo_pid, 'L:2', DATE_SUB(@today_kst, INTERVAL 1 DAY), NULL),
    (@demo_pid, 'L:3', @today_kst, NULL);

INSERT INTO challenge_tier_log (participant_id, tier, reached_at)
VALUES
    (@demo_pid, 'BRONZE', DATE_SUB(NOW(), INTERVAL 1 DAY)),
    (@demo_pid, 'SILVER', DATE_SUB(NOW(), INTERVAL 1 DAY)),
    (@demo_pid, 'GOLD',   NOW());

SET SQL_SAFE_UPDATES = 1;

-- 세팅 결과 확인
SELECT member_id, plan_type, daily_free_used, ai_credits FROM member_membership WHERE member_id = @demo_member_id;
SELECT c.challenge_id, c.title, c.is_official, cp.current_count, c.target_count, cp.status
FROM challenge c
JOIN challenge_participant cp ON cp.challenge_id = c.challenge_id
WHERE c.challenge_id = 900 AND cp.member_id = @demo_member_id;