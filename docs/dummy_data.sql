USE resolve_db;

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

-- 4. 학습 챌린지 & 커뮤니티 샘플 (F1312~F1315 테스트용)
INSERT INTO challenge (challenge_id, creator_id, title, description, category, target_count, start_date, end_date)
VALUES
  (1, 1, '7일 연속 오답 3문제 격파 챌린지', '매일 틀린 문제 3개씩 선수 개념까지 완벽 복습하기!', '전체', 21, DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 10 DAY))
ON DUPLICATE KEY UPDATE title = VALUES(title);

INSERT INTO challenge_participant (participant_id, challenge_id, member_id, current_count, progress_rate, status)
VALUES
  (1, 1, 1, 8, 38.10, 'IN_PROGRESS'),
  (2, 1, 2, 5, 23.81, 'IN_PROGRESS')
ON DUPLICATE KEY UPDATE current_count = VALUES(current_count);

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
