USE resolve_db;

-- 실행 순서: 새 DB 는 schema.sql 다음, 기존 DB 는 docs/migrations/006 · 007 · 008 을 적용한 다음에 실행한다.
-- 다시 실행해도 같은 결과가 되도록 ON DUPLICATE KEY UPDATE · 지우고 다시 만들기를 쓴다.
-- [가드] 007(챌린지 등급 · STREAK_SOLVE) 전 DB 면 여기서 1146 오류로 멈춰 아무것도 바뀌지 않는다.
--        (007 이 challenge_tier_log 생성과 goal_type CHECK 확장을 함께 하므로, 테이블이 있으면 CHECK 도 갱신된 상태다)
SELECT 1 FROM challenge_tier_log LIMIT 0;
-- [가드] 008(게시글 좋아요) 전 DB 면 마지막 6절에서 실패하므로, 아무것도 바꾸기 전에 여기서 멈춘다.
SELECT 1 FROM board_like LIMIT 0;

-- 1. 테스트 회원 2명 (비밀번호는 임시 평문/더미 해시 — 추후 Spring Security BCrypt로 교체)
INSERT INTO member (member_id, email, password, name, nickname, school_level, grade, target_level, daily_goal_count)
VALUES
  (1, 'test1@resolve.com', '$2a$10$dummyhashforresolveuser01', '최경환', '경환튜터', '중학교', '1학년', '통계와 방정식 1등급 정복', 5),
  (2, 'test2@resolve.com', '$2a$10$dummyhashforresolveuser02', '김영효', '영효개발자', '고등학교', '1학년', '고1 공통수학 완성', 5)
ON DUPLICATE KEY UPDATE nickname = VALUES(nickname);

-- 2. 최근 7일 내 일일 학습 세션 (member_id = 1)
INSERT INTO study_log (log_id, member_id, study_date, title, memo)
VALUES
  (1, 1, DATE_SUB(CURDATE(), INTERVAL 4 DAY), '중1 도수분포표 집중 연습', '계급값 구하는 부분이 헷갈림'),
  (2, 1, DATE_SUB(CURDATE(), INTERVAL 2 DAY), '중1 문자와 식 & 유리수 복습', '부호 실수를 줄이자'),
  (3, 1, CURDATE(), '오답 재풀이 및 통계 점검', '도수분포표 평균 다시 도전')
ON DUPLICATE KEY UPDATE title = VALUES(title);

-- 3. 개별 문제 풀이 및 오답노트 상세 (problem_id 1~10, 200~205 등 실존 ID 사용)
INSERT INTO study_log_detail
  (detail_id, log_id, member_id, problem_id, submitted_answer, is_correct, is_wrong_note, is_resolved, wrong_reason, wrong_memo, solved_seconds, solved_at)
VALUES
  (1, 1, 1, 1, '①', 0, 1, 0, '개념부족', '계급값과 도수를 곱하는 걸 깜빡함', 140, NOW() - INTERVAL 4 DAY),
  (2, 1, 1, 2, '①', 0, 1, 0, '개념부족', '도수분포표에서 1시간 이상 구간만 뽑는 걸 놓침', 180, NOW() - INTERVAL 4 DAY),
  (3, 1, 1, 3, '③', 1, 0, 0, NULL, NULL, 95, NOW() - INTERVAL 4 DAY),
  (4, 2, 1, 180, '②', 1, 0, 0, NULL, NULL, 70, NOW() - INTERVAL 2 DAY),
  (5, 2, 1, 181, '④', 1, 0, 0, NULL, NULL, 85, NOW() - INTERVAL 2 DAY),
  (6, 2, 1, 230, '③', 0, 1, 0, '계산실수', '분배법칙 부호 반전 실수', 110, NOW() - INTERVAL 2 DAY),
  (7, 3, 1, 4, '②', 0, 1, 0, '개념부족', '도수분포표 전체 합계 계산 실수', 155, NOW() - INTERVAL 1 HOUR),
  (8, 3, 1, 5, '①', 1, 0, 0, NULL, NULL, 90, NOW() - INTERVAL 30 MINUTE)
ON DUPLICATE KEY UPDATE wrong_memo = VALUES(wrong_memo);

-- 3-1. 연속 풀기 시연용 풀이 (설계 §15-5, Q33): 회원 1 이 D-3 ~ 오늘 매일 1문제씩 맞힌 기록 → 챌린지 7 에서 4일 연속(실버).
--      위 3절 풀이는 처음 적재한 날짜에 고정되므로(다시 실행해도 solved_at 을 바꾸지 않음), 연속 기록은 이 4건만으로 만든다.
--      번호는 다른 데이터와 겹치지 않도록 901 번대를 쓰고, 다시 실행하면 날짜를 오늘 기준으로 다시 맞춘다.
--      ⚠️ 회원 1 의 대시보드(학습 잔디 · 통계)에 학습일이 늘어난다.
INSERT INTO study_log (log_id, member_id, study_date, title, memo)
VALUES
  (901, 1, DATE_SUB(CURDATE(), INTERVAL 3 DAY), '확률과 통계 하루 한 문제', '연속 풀기 1일째'),
  (902, 1, DATE_SUB(CURDATE(), INTERVAL 2 DAY), '확률과 통계 하루 한 문제', '연속 풀기 2일째'),
  (903, 1, DATE_SUB(CURDATE(), INTERVAL 1 DAY), '확률과 통계 하루 한 문제', '연속 풀기 3일째'),
  (904, 1, CURDATE(), '확률과 통계 하루 한 문제', '연속 풀기 4일째')
ON DUPLICATE KEY UPDATE member_id = VALUES(member_id), study_date = VALUES(study_date), title = VALUES(title),
                        memo = VALUES(memo);

INSERT INTO study_log_detail
  (detail_id, log_id, member_id, problem_id, submitted_answer, is_correct, is_wrong_note, is_resolved, wrong_reason, wrong_memo, solved_seconds, solved_at)
VALUES
  (901, 901, 1, 6, '⑤', 1, 0, 0, NULL, NULL, 120, DATE_SUB(CURDATE(), INTERVAL 3 DAY) + INTERVAL 10 HOUR),
  (902, 902, 1, 7, '③', 1, 0, 0, NULL, NULL, 100, DATE_SUB(CURDATE(), INTERVAL 2 DAY) + INTERVAL 10 HOUR),
  (903, 903, 1, 8, '③', 1, 0, 0, NULL, NULL, 110, DATE_SUB(CURDATE(), INTERVAL 1 DAY) + INTERVAL 10 HOUR),
  (904, 904, 1, 9, '④', 1, 0, 0, NULL, NULL, 90, LEAST(NOW(), CURDATE() + INTERVAL 10 HOUR))
ON DUPLICATE KEY UPDATE log_id = VALUES(log_id), member_id = VALUES(member_id), problem_id = VALUES(problem_id),
                        submitted_answer = VALUES(submitted_answer), is_correct = VALUES(is_correct),
                        is_wrong_note = VALUES(is_wrong_note), solved_at = VALUES(solved_at);

-- 4. 학습 챌린지 & 커뮤니티 샘플 (F1312~F1315 테스트용)
--    목표 유형별 예시 (설계 docs/challenge_design.md §3-6, §12-2 ③).
--    진행도는 원장(challenge_progress_log)과 맞는 값만 넣는다: 원장은 위 3절의 실제 풀이 기록에서 만들고,
--    current_count · progress_rate 는 원장 행 수로 다시 계산한다.
--    챌린지 1(WRONG_RESOLVE)은 극복한 오답이 없어 진행도 0 이다.
INSERT INTO challenge (challenge_id, creator_id, title, description, category, goal_type, target_count,
                       daily_min, max_participants, start_date, end_date, is_official)
VALUES
  (1, 1, '7일 연속 오답 3문제 격파 챌린지', '매일 틀린 문제 3개씩 선수 개념까지 완벽 복습하기!', '전체',
   'WRONG_RESOLVE', 21, NULL, NULL, DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 10 DAY), 0),
  (2, 1, '12월 공식 100문제 챌린지', '서로 다른 문제 100개를 풀어 봐요.', '전체',
   'SOLVE_COUNT', 100, NULL, NULL, DATE_SUB(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 25 DAY), 1),
  (3, 2, '기하 정답 20개 모으기', '기하 문제를 20개 맞혀 봐요.', '기하',
   'CORRECT_COUNT', 20, NULL, NULL, CURDATE(), DATE_ADD(CURDATE(), INTERVAL 14 DAY), 0),
  (4, 1, '매일 3문제 출석 14일', '하루에 서로 다른 문제 3개 이상 풀면 출석이에요.', '전체',
   'STUDY_DAYS', 14, 3, NULL, DATE_SUB(CURDATE(), INTERVAL 2 DAY), DATE_ADD(CURDATE(), INTERVAL 12 DAY), 0),
  (5, 2, '다음 주 확률과 통계 30문제', '다음 주에 확률과 통계 문제 30개를 풀어 봐요.', '확률과 통계',
   'SOLVE_COUNT', 30, NULL, 10, DATE_ADD(CURDATE(), INTERVAL 7 DAY), DATE_ADD(CURDATE(), INTERVAL 21 DAY), 0),
  (6, 1, '지난달 함수 정답 10개', '함수 문제를 10개 맞혀 봐요.', '함수',
   'CORRECT_COUNT', 10, NULL, NULL, DATE_SUB(CURDATE(), INTERVAL 40 DAY), DATE_SUB(CURDATE(), INTERVAL 10 DAY), 0),
  -- 7: 공식 연속 풀기 (STREAK_SOLVE, §15-5). 관리자 API(F1320)가 아직 없어 더미로 만든다. 개설자는 챌린지 2 처럼 회원 1
  --    → 진행 중 탭 첫 화면: 공식 7 · 2 (종료 임박순) 다음 1 · 4 · 3 → 5유형이 모두 보인다
  (7, 1, '공식 7일 연속 풀기 챌린지', '하루에 한 문제라도 7일 동안 이어 가요. 끊겨도 가장 길게 이은 기록은 남아요.', '전체',
   'STREAK_SOLVE', 7, 1, NULL, DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 11 DAY), 1)
ON DUPLICATE KEY UPDATE title = VALUES(title), description = VALUES(description), category = VALUES(category),
                        goal_type = VALUES(goal_type), target_count = VALUES(target_count),
                        daily_min = VALUES(daily_min), max_participants = VALUES(max_participants),
                        start_date = VALUES(start_date), end_date = VALUES(end_date),
                        is_official = VALUES(is_official);

-- 참여자 (개설자는 자동 참여). 집계 시작 시각 counting_since 는 챌린지 시작일 0시.
INSERT INTO challenge_participant (participant_id, challenge_id, member_id, current_count, progress_rate, status,
                                   joined_at, counting_since)
VALUES
  (1, 1, 1, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_SUB(CURDATE(), INTERVAL 3 DAY)),
  (2, 1, 2, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_SUB(CURDATE(), INTERVAL 3 DAY)),
  (3, 2, 1, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 5 DAY), DATE_SUB(CURDATE(), INTERVAL 5 DAY)),
  (4, 2, 2, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 5 DAY), DATE_SUB(CURDATE(), INTERVAL 5 DAY)),
  (5, 3, 2, 0, 0.00, 'IN_PROGRESS', CURDATE(), CURDATE()),
  (6, 4, 1, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 2 DAY), DATE_SUB(CURDATE(), INTERVAL 2 DAY)),
  (7, 5, 2, 0, 0.00, 'IN_PROGRESS', CURDATE(), CURDATE()),
  (8, 6, 1, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 40 DAY), DATE_SUB(CURDATE(), INTERVAL 40 DAY)),
  (9, 7, 1, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_SUB(CURDATE(), INTERVAL 3 DAY)),
  (10, 7, 2, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_SUB(CURDATE(), INTERVAL 3 DAY))
ON DUPLICATE KEY UPDATE current_count = VALUES(current_count), progress_rate = VALUES(progress_rate),
                        status = VALUES(status), joined_at = VALUES(joined_at),
                        counting_since = VALUES(counting_since), completed_at = NULL, dropped_at = NULL;

-- 원장을 다시 만든다 (다시 실행해도 같은 결과). 이전 레거시(L:n) 행도 지운다.
DELETE FROM challenge_progress_log WHERE participant_id BETWEEN 1 AND 10;

-- 챌린지 2 (SOLVE_COUNT, 전체): 회원 1 이 기간 안에 푼 서로 다른 문제 → P:문제ID (8개)
INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id)
SELECT 3, CONCAT('P:', d.problem_id), DATE(MIN(d.solved_at)), MIN(d.detail_id)
FROM study_log_detail d
WHERE d.member_id = 1 AND d.solved_at >= DATE_SUB(CURDATE(), INTERVAL 5 DAY)
GROUP BY d.problem_id;

-- 챌린지 4 (STUDY_DAYS, 하루 3문제): 회원 1 이 서로 다른 문제 3개 이상 푼 날 → D:날짜 (2일 전 1일)
INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id)
SELECT 6, CONCAT('D:', x.day), x.day, x.source_detail_id
FROM (SELECT DATE(d.solved_at) AS day, MIN(d.detail_id) AS source_detail_id
      FROM study_log_detail d
      WHERE d.member_id = 1 AND d.solved_at >= DATE_SUB(CURDATE(), INTERVAL 2 DAY)
      GROUP BY DATE(d.solved_at)
      HAVING COUNT(DISTINCT d.problem_id) >= 3) x;

-- 챌린지 7 (STREAK_SOLVE, 하루 1문제): 회원 1 이 서로 다른 문제 1개 이상 푼 날 → D:날짜 (D-3 ~ 오늘 4일)
INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id)
SELECT 9, CONCAT('D:', x.day), x.day, x.source_detail_id
FROM (SELECT DATE(d.solved_at) AS day, MIN(d.detail_id) AS source_detail_id
      FROM study_log_detail d
      WHERE d.member_id = 1 AND d.solved_at >= DATE_SUB(CURDATE(), INTERVAL 3 DAY)
      GROUP BY DATE(d.solved_at)
      HAVING COUNT(DISTINCT d.problem_id) >= 1) x;

-- current_count · progress_rate 를 원장 행 수로 맞춘다 (목표를 넘지 않음)
UPDATE challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
SET cp.current_count = LEAST((SELECT COUNT(*) FROM challenge_progress_log l WHERE l.participant_id = cp.participant_id),
                             c.target_count),
    cp.progress_rate = ROUND(LEAST((SELECT COUNT(*) FROM challenge_progress_log l WHERE l.participant_id = cp.participant_id),
                                   c.target_count) * 100 / c.target_count, 2)
WHERE cp.participant_id BETWEEN 1 AND 8;

-- 연속형(챌린지 7)은 원장 행 수가 아니라 최장 연속 일수다 (§14-4). 날짜 - 순번이 같은 묶음 = 이어진 날들
UPDATE challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
LEFT JOIN (SELECT r.participant_id, MAX(r.len) AS best
           FROM (SELECT s.participant_id, COUNT(*) AS len
                 FROM (SELECT l.participant_id,
                              TO_DAYS(l.activity_date)
                                - ROW_NUMBER() OVER (PARTITION BY l.participant_id ORDER BY l.activity_date) AS grp
                       FROM challenge_progress_log l
                       WHERE l.participant_id IN (9, 10) AND l.activity_date IS NOT NULL) s
                 GROUP BY s.participant_id, s.grp) r
           GROUP BY r.participant_id) b ON b.participant_id = cp.participant_id
SET cp.current_count = LEAST(COALESCE(b.best, 0), c.target_count),
    cp.progress_rate = ROUND(LEAST(COALESCE(b.best, 0), c.target_count) * 100 / c.target_count, 2)
WHERE cp.participant_id IN (9, 10);

-- 등급 도달 기록을 위 진행도에 맞춘다 (§14-3, 007 이관과 같은 식, 시각은 모르므로 NULL)
DELETE FROM challenge_tier_log WHERE participant_id BETWEEN 1 AND 10;
INSERT IGNORE INTO challenge_tier_log (participant_id, tier, reached_at)
SELECT cp.participant_id, t.tier, NULL
FROM challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
JOIN (SELECT 'BRONZE' AS tier, 25 AS pct, 50 AS next_pct
      UNION ALL SELECT 'SILVER', 50, 75
      UNION ALL SELECT 'GOLD', 75, 100
      UNION ALL SELECT 'MASTER', 100, NULL) t
WHERE cp.participant_id BETWEEN 1 AND 10
  AND cp.current_count >= GREATEST(1, CEIL(c.target_count * t.pct / 100))
  AND (t.next_pct IS NULL
       OR GREATEST(1, CEIL(c.target_count * t.next_pct / 100)) <> GREATEST(1, CEIL(c.target_count * t.pct / 100)));

INSERT INTO board (board_id, member_id, problem_id, board_type, title, content)
VALUES
  (1, 1, 2, 'QUESTION', '도수분포표에서 평균 구할 때 계급값 기준이 헷갈려요', '60 이상 80 미만이면 계급값을 70으로 잡는 게 맞나요?')
ON DUPLICATE KEY UPDATE title = VALUES(title);

INSERT INTO comment (comment_id, board_id, member_id, content)
VALUES
  (1, 1, 2, '네! 양 끝값의 중앙값인 (60+80)/2 = 70으로 계산하고 도수를 곱해주면 됩니다!')
ON DUPLICATE KEY UPDATE content = VALUES(content);
-- 5. 팔로우 샘플 (F1311 테스트용) — 맞팔로우와 한쪽 팔로우를 섞는다.
--    회원 3 · 4 는 팔로우 관계를 만들기 위한 더미 회원이다. (비밀번호는 더미 해시라 로그인할 수 없음)
--    이미 같은 ID · 이메일의 회원이 있으면 건드리지 않도록 INSERT IGNORE 를 쓴다.
INSERT IGNORE INTO member (member_id, email, password, name, nickname, school_level, grade, target_level, daily_goal_count)
VALUES
  (3, 'test3@resolve.com', '$2a$10$dummyhashforresolveuser03', '이수학', '수학좋아', '고등학교', '2학년', '수열 마스터', 5),
  (4, 'test4@resolve.com', '$2a$10$dummyhashforresolveuser04', '박풀이', '풀이요정', '중학교', '3학년', '함수 그래프 정복', 5);

--   1 ↔ 2 맞팔로우, 1 ↔ 4 맞팔로우
--   3 → 1, 3 → 2 한쪽 팔로우 (1 · 2 는 3 을 팔로우하지 않음)
--   2 → 4 한쪽 팔로우 (4 는 2 를 팔로우하지 않음)
--   결과: 회원 1 = 팔로잉 2 (2, 4) · 팔로워 3 (2, 3, 4) / 회원 2 = 팔로잉 2 (1, 4) · 팔로워 2 (1, 3)
--         회원 3 = 팔로잉 2 · 팔로워 0 / 회원 4 = 팔로잉 1 · 팔로워 2
INSERT IGNORE INTO member_follow (follower_id, following_id)
VALUES
  (1, 2), (2, 1),
  (1, 4), (4, 1),
  (3, 1), (3, 2),
  (2, 4);

-- 6. 게시글 좋아요 샘플 (F1314 테스트용) — 회원 3 · 4 가 위 5절에서 만들어지므로 그 뒤에 넣는다.
--    게시글 1 (회원 1 의 질문) 에 회원 2 · 3 · 4 가 좋아요 → likeCount 3. 회원 1 은 누르지 않았다(likedByMe 확인용).
--    이미 있는 좋아요는 건드리지 않도록 INSERT IGNORE 를 쓴다. (uk_board_like)
INSERT IGNORE INTO board_like (board_id, member_id)
VALUES
  (1, 2),
  (1, 3),
  (1, 4);
