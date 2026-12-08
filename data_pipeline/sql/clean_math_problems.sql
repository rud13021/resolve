-- ============================================================================
-- Re:Solve 문제 은행 & 개념 사전 일괄 정제 스크립트 (MySQL 8.4 / v2.1)
-- 사용법: MySQL Workbench에서 전체 실행 (여러 번 실행해도 안전)
-- ============================================================================

USE resolve_db;

SET SQL_SAFE_UPDATES = 0;

-- [실행 전] 현재 전체 문항 수 확인
SELECT COUNT(*) AS before_problem_count FROM math_problems;

-- 1) 본문 OCR 오타 일괄 교정
UPDATE math_problems
SET question_text = REPLACE(
                        REPLACE(
                            REPLACE(
                                REPLACE(question_text, '옿지', '옳지'),
                            '앝은', '않은'),
                        '올지 않은', '옳지 않은'),
                    'qkswlfmadl', '반지름이')
WHERE question_text REGEXP '옿지|앝은|올지 않은|qkswlfmadl';

-- 2) 객관식 보기 '⑤ ... / ⑤ ...' 중복 제거
UPDATE math_problems
SET choices = TRIM(TRAILING ' /' FROM REGEXP_REPLACE(choices, '(⑤[^⑤]+)[[:space:]]*/?[[:space:]]*⑤.*$', '$1'))
WHERE choices REGEXP '⑤.*⑤';

-- 3) KMMLU 집합·여사건 평문 여집합 표기 보정 (Ac -> Aᶜ, Bc -> Bᶜ, )c -> )ᶜ)
UPDATE math_problems
SET question_text = REGEXP_REPLACE(question_text, '([A-Z\\)])c(?![a-zA-Z])', '$1ᶜ', 1, 0, 'c'),
    choices = CASE
        WHEN choices IS NOT NULL
        THEN REGEXP_REPLACE(choices, '([A-Z\\)])c(?![a-zA-Z])', '$1ᶜ', 1, 0, 'c')
        ELSE choices
    END
WHERE problem_code IN (
    'KMMLU_Math_train_14',
    'KMMLU_Math_train_18',
    'KMMLU_Math_train_41',
    'KMMLU_Math_test_171',
    'KMMLU_Math_test_220',
    'KMMLU_Math_test_289'
);

-- 4) KMMLU 개별 오타 및 행렬 지수·역행렬 표기 보정
UPDATE math_problems
SET question_text = REPLACE(question_text, 'A2+(3A-1)2', 'A²+(3A⁻¹)²')
WHERE problem_code = 'KMMLU_Math_test_187';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'A2+B2', 'A²+B²')
WHERE problem_code = 'KMMLU_Math_test_208';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'B)1,2)', 'B(1,2)')
WHERE problem_code = 'KMMLU_Math_test_10';

-- 5) KMMLU 평문 거듭제곱(한 자리 및 두~세 자리 지수) 위첨자 일괄 보정 (LaTeX 미포함 평문 한정)
-- 5-1) 소괄호·가우스 대괄호 뒤 거듭제곱: (x-1)2 -> (x-1)², 2[x]2 -> 2[x]², (x+1)10 -> (x+1)¹⁰
UPDATE math_problems
SET question_text = CASE
        WHEN question_text NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(question_text,
                              '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])1(?=[0-9])', '$1¹', 1, 0, 'c'),
                            '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])2', '$1²', 1, 0, 'c'),
                          '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])3', '$1³', 1, 0, 'c'),
                        '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])4', '$1⁴', 1, 0, 'c'),
                      '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])5', '$1⁵', 1, 0, 'c'),
                    '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])6', '$1⁶', 1, 0, 'c'),
                  '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])7', '$1⁷', 1, 0, 'c'),
                '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])8', '$1⁸', 1, 0, 'c'),
              '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])9', '$1⁹', 1, 0, 'c')
        ELSE question_text
    END,
    choices = CASE
        WHEN choices IS NOT NULL AND choices NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(choices,
                              '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])1(?=[0-9])', '$1¹', 1, 0, 'c'),
                            '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])2', '$1²', 1, 0, 'c'),
                          '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])3', '$1³', 1, 0, 'c'),
                        '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])4', '$1⁴', 1, 0, 'c'),
                      '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])5', '$1⁵', 1, 0, 'c'),
                    '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])6', '$1⁶', 1, 0, 'c'),
                  '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])7', '$1⁷', 1, 0, 'c'),
                '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])8', '$1⁸', 1, 0, 'c'),
              '(?<=[a-zA-Z0-9\\)\\]ᶜ²³⁴])([\\)\\]])9', '$1⁹', 1, 0, 'c')
        ELSE choices
    END
WHERE problem_code LIKE 'KMMLU_%';

-- 5-2) 주요 변수(x, y, z, t) 거듭제곱: x2 -> x², t3 -> t³, x11 -> x¹1 (5-4에서 x¹¹ 완성)
UPDATE math_problems
SET question_text = CASE
        WHEN question_text NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(question_text,
                              '(?<!ma|co|de|qr|in)([xyzt])1(?=[0-9])', '$1¹', 1, 0, 'c'),
                            '(?<!ma|co|de|qr|in)([xyzt])2', '$1²', 1, 0, 'c'),
                          '(?<!ma|co|de|qr|in)([xyzt])3', '$1³', 1, 0, 'c'),
                        '(?<!ma|co|de|qr|in)([xyzt])4', '$1⁴', 1, 0, 'c'),
                      '(?<!ma|co|de|qr|in)([xyzt])5', '$1⁵', 1, 0, 'c'),
                    '(?<!ma|co|de|qr|in)([xyzt])6', '$1⁶', 1, 0, 'c'),
                  '(?<!ma|co|de|qr|in)([xyzt])7', '$1⁷', 1, 0, 'c'),
                '(?<!ma|co|de|qr|in)([xyzt])8', '$1⁸', 1, 0, 'c'),
              '(?<!ma|co|de|qr|in)([xyzt])9', '$1⁹', 1, 0, 'c')
        ELSE question_text
    END,
    choices = CASE
        WHEN choices IS NOT NULL AND choices NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(choices,
                              '(?<!ma|co|de|qr|in)([xyzt])1(?=[0-9])', '$1¹', 1, 0, 'c'),
                            '(?<!ma|co|de|qr|in)([xyzt])2', '$1²', 1, 0, 'c'),
                          '(?<!ma|co|de|qr|in)([xyzt])3', '$1³', 1, 0, 'c'),
                        '(?<!ma|co|de|qr|in)([xyzt])4', '$1⁴', 1, 0, 'c'),
                      '(?<!ma|co|de|qr|in)([xyzt])5', '$1⁵', 1, 0, 'c'),
                    '(?<!ma|co|de|qr|in)([xyzt])6', '$1⁶', 1, 0, 'c'),
                  '(?<!ma|co|de|qr|in)([xyzt])7', '$1⁷', 1, 0, 'c'),
                '(?<!ma|co|de|qr|in)([xyzt])8', '$1⁸', 1, 0, 'c'),
              '(?<!ma|co|de|qr|in)([xyzt])9', '$1⁹', 1, 0, 'c')
        ELSE choices
    END
WHERE problem_code LIKE 'KMMLU_%'
  AND NOT REGEXP_LIKE(
      CONCAT(question_text, ' ', IFNULL(choices, '')),
      '(?<![a-zA-Z])[xyzt][01](?![0-9])',
      'c'
  );

-- 5-3) 상수·매개변수(a, b, c, k, r, p, q) 거듭제곱 (수열 문항 및 0/1 첨자 문항 제외)
UPDATE math_problems
SET question_text = CASE
        WHEN question_text NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(question_text,
                              '(?<!se|cs|ar|ex)([abckrpq])1(?=[0-9])', '$1¹', 1, 0, 'c'),
                            '(?<!se|cs|ar|ex)([abckrpq])2', '$1²', 1, 0, 'c'),
                          '(?<!se|cs|ar|ex)([abckrpq])3', '$1³', 1, 0, 'c'),
                        '(?<!se|cs|ar|ex)([abckrpq])4', '$1⁴', 1, 0, 'c'),
                      '(?<!se|cs|ar|ex)([abckrpq])5', '$1⁵', 1, 0, 'c'),
                    '(?<!se|cs|ar|ex)([abckrpq])6', '$1⁶', 1, 0, 'c'),
                  '(?<!se|cs|ar|ex)([abckrpq])7', '$1⁷', 1, 0, 'c'),
                '(?<!se|cs|ar|ex)([abckrpq])8', '$1⁸', 1, 0, 'c'),
              '(?<!se|cs|ar|ex)([abckrpq])9', '$1⁹', 1, 0, 'c')
        ELSE question_text
    END,
    choices = CASE
        WHEN choices IS NOT NULL AND choices NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(choices,
                              '(?<!se|cs|ar|ex)([abckrpq])1(?=[0-9])', '$1¹', 1, 0, 'c'),
                            '(?<!se|cs|ar|ex)([abckrpq])2', '$1²', 1, 0, 'c'),
                          '(?<!se|cs|ar|ex)([abckrpq])3', '$1³', 1, 0, 'c'),
                        '(?<!se|cs|ar|ex)([abckrpq])4', '$1⁴', 1, 0, 'c'),
                      '(?<!se|cs|ar|ex)([abckrpq])5', '$1⁵', 1, 0, 'c'),
                    '(?<!se|cs|ar|ex)([abckrpq])6', '$1⁶', 1, 0, 'c'),
                  '(?<!se|cs|ar|ex)([abckrpq])7', '$1⁷', 1, 0, 'c'),
                '(?<!se|cs|ar|ex)([abckrpq])8', '$1⁸', 1, 0, 'c'),
              '(?<!se|cs|ar|ex)([abckrpq])9', '$1⁹', 1, 0, 'c')
        ELSE choices
    END
WHERE problem_code LIKE 'KMMLU_%'
  AND NOT REGEXP_LIKE(
      CONCAT(question_text, ' ', IFNULL(choices, '')),
      '수열|등차|등비|첫째항|일반항',
      'c'
  )
  AND NOT REGEXP_LIKE(
      CONCAT(question_text, ' ', IFNULL(choices, '')),
      '(?<![a-zA-Z])[abckrpq][01](?![0-9])',
      'c'
  );

-- 5-4) 두~세 자리 지수의 후속 숫자(0~9) 위첨자 연쇄 변환 (x¹1 -> x¹¹, x¹00 -> x¹⁰⁰)
UPDATE math_problems
SET question_text = CASE
        WHEN question_text NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(
                              REGEXP_REPLACE(question_text,
                                '([⁰¹²³⁴⁵⁶⁷⁸⁹])0', '$1⁰', 1, 0, 'c'),
                              '([⁰¹²³⁴⁵⁶⁷⁸⁹])1', '$1¹', 1, 0, 'c'),
                            '([⁰¹²³⁴⁵⁶⁷⁸⁹])2', '$1²', 1, 0, 'c'),
                          '([⁰¹²³⁴⁵⁶⁷⁸⁹])3', '$1³', 1, 0, 'c'),
                        '([⁰¹²³⁴⁵⁶⁷⁸⁹])4', '$1⁴', 1, 0, 'c'),
                      '([⁰¹²³⁴⁵⁶⁷⁸⁹])5', '$1⁵', 1, 0, 'c'),
                    '([⁰¹²³⁴⁵⁶⁷⁸⁹])6', '$1⁶', 1, 0, 'c'),
                  '([⁰¹²³⁴⁵⁶⁷⁸⁹])7', '$1⁷', 1, 0, 'c'),
                '([⁰¹²³⁴⁵⁶⁷⁸⁹])8', '$1⁸', 1, 0, 'c'),
              '([⁰¹²³⁴⁵⁶⁷⁸⁹])9', '$1⁹', 1, 0, 'c')
        ELSE question_text
    END,
    choices = CASE
        WHEN choices IS NOT NULL AND choices NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(
                              REGEXP_REPLACE(choices,
                                '([⁰¹²³⁴⁵⁶⁷⁸⁹])0', '$1⁰', 1, 0, 'c'),
                              '([⁰¹²³⁴⁵⁶⁷⁸⁹])1', '$1¹', 1, 0, 'c'),
                            '([⁰¹²³⁴⁵⁶⁷⁸⁹])2', '$1²', 1, 0, 'c'),
                          '([⁰¹²³⁴⁵⁶⁷⁸⁹])3', '$1³', 1, 0, 'c'),
                        '([⁰¹²³⁴⁵⁶⁷⁸⁹])4', '$1⁴', 1, 0, 'c'),
                      '([⁰¹²³⁴⁵⁶⁷⁸⁹])5', '$1⁵', 1, 0, 'c'),
                    '([⁰¹²³⁴⁵⁶⁷⁸⁹])6', '$1⁶', 1, 0, 'c'),
                  '([⁰¹²³⁴⁵⁶⁷⁸⁹])7', '$1⁷', 1, 0, 'c'),
                '([⁰¹²³⁴⁵⁶⁷⁸⁹])8', '$1⁸', 1, 0, 'c'),
              '([⁰¹²³⁴⁵⁶⁷⁸⁹])9', '$1⁹', 1, 0, 'c')
        ELSE choices
    END
WHERE problem_code LIKE 'KMMLU_%'
  AND CONCAT(question_text, ' ', IFNULL(choices, '')) REGEXP '[⁰¹²³⁴⁵⁶⁷⁸⁹][0-9]';

-- 3자리 지수(예: x¹⁰0 -> x¹⁰⁰)까지 마무리 변환
UPDATE math_problems
SET question_text = CASE
        WHEN question_text NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(
                              REGEXP_REPLACE(question_text,
                                '([⁰¹²³⁴⁵⁶⁷⁸⁹])0', '$1⁰', 1, 0, 'c'),
                              '([⁰¹²³⁴⁵⁶⁷⁸⁹])1', '$1¹', 1, 0, 'c'),
                            '([⁰¹²³⁴⁵⁶⁷⁸⁹])2', '$1²', 1, 0, 'c'),
                          '([⁰¹²³⁴⁵⁶⁷⁸⁹])3', '$1³', 1, 0, 'c'),
                        '([⁰¹²³⁴⁵⁶⁷⁸⁹])4', '$1⁴', 1, 0, 'c'),
                      '([⁰¹²³⁴⁵⁶⁷⁸⁹])5', '$1⁵', 1, 0, 'c'),
                    '([⁰¹²³⁴⁵⁶⁷⁸⁹])6', '$1⁶', 1, 0, 'c'),
                  '([⁰¹²³⁴⁵⁶⁷⁸⁹])7', '$1⁷', 1, 0, 'c'),
                '([⁰¹²³⁴⁵⁶⁷⁸⁹])8', '$1⁸', 1, 0, 'c'),
              '([⁰¹²³⁴⁵⁶⁷⁸⁹])9', '$1⁹', 1, 0, 'c')
        ELSE question_text
    END,
    choices = CASE
        WHEN choices IS NOT NULL AND choices NOT LIKE '%$%' THEN
            REGEXP_REPLACE(
              REGEXP_REPLACE(
                REGEXP_REPLACE(
                  REGEXP_REPLACE(
                    REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(
                              REGEXP_REPLACE(choices,
                                '([⁰¹²³⁴⁵⁶⁷⁸⁹])0', '$1⁰', 1, 0, 'c'),
                              '([⁰¹²³⁴⁵⁶⁷⁸⁹])1', '$1¹', 1, 0, 'c'),
                            '([⁰¹²³⁴⁵⁶⁷⁸⁹])2', '$1²', 1, 0, 'c'),
                          '([⁰¹²³⁴⁵⁶⁷⁸⁹])3', '$1³', 1, 0, 'c'),
                        '([⁰¹²³⁴⁵⁶⁷⁸⁹])4', '$1⁴', 1, 0, 'c'),
                      '([⁰¹²³⁴⁵⁶⁷⁸⁹])5', '$1⁵', 1, 0, 'c'),
                    '([⁰¹²³⁴⁵⁶⁷⁸⁹])6', '$1⁶', 1, 0, 'c'),
                  '([⁰¹²³⁴⁵⁶⁷⁸⁹])7', '$1⁷', 1, 0, 'c'),
                '([⁰¹²³⁴⁵⁶⁷⁸⁹])8', '$1⁸', 1, 0, 'c'),
              '([⁰¹²³⁴⁵⁶⁷⁸⁹])9', '$1⁹', 1, 0, 'c')
        ELSE choices
    END
WHERE problem_code LIKE 'KMMLU_%'
  AND CONCAT(question_text, ' ', IFNULL(choices, '')) REGEXP '[⁰¹²³⁴⁵⁶⁷⁸⁹][0-9]';

-- 6) 비표준 LaTeX 매크로(\differentialD -> \mathrm{d}) 일괄 표준화 (개념 사전 & 문제 본문/해설)
UPDATE math_concepts
SET name = REPLACE(name, '\\differentialD', '\\mathrm{d}'),
    description = CASE
        WHEN description IS NOT NULL THEN REPLACE(description, '\\differentialD', '\\mathrm{d}')
        ELSE description
    END
WHERE INSTR(name, '\\differentialD') > 0
   OR (description IS NOT NULL AND INSTR(description, '\\differentialD') > 0);

UPDATE math_problems
SET question_text = REPLACE(question_text, '\\differentialD', '\\mathrm{d}'),
    solution = CASE
        WHEN solution IS NOT NULL THEN REPLACE(solution, '\\differentialD', '\\mathrm{d}')
        ELSE solution
    END
WHERE INSTR(question_text, '\\differentialD') > 0
   OR (solution IS NOT NULL AND INSTR(solution, '\\differentialD') > 0);

-- 7) 정답 문항이 오답노트로 잘못 등록된 기존 테스트 레코드 정리
UPDATE study_log_detail
SET is_wrong_note = 0
WHERE is_correct = 1
  AND is_wrong_note = 1;

-- 8) 이미지 필수 · 조건 누락 · 표 셀 수식 깨짐 불량 문항 안전 삭제
--    (이미 풀이/AI로그/게시글에 참조된 문항은 FK 보호를 위해 자동 제외)
DELETE FROM math_problems
WHERE (
    question_text REGEXP '오른쪽[[:space:]]*(그림|그래프)|아래[[:space:]]*(그림|그래프)|다음[[:space:]]*그림|그려져|화살표|색칠한[[:space:]]*부분'
    OR question_text REGEXP '\\$[0-9]+</(span|td)>'
    OR (
        question_text LIKE '%다음 조건을 만족할 때%'
        AND question_text NOT LIKE '%<%'
        AND question_text NOT LIKE '%>%'
        AND question_text NOT LIKE '%=%'
    )
)
  AND NOT EXISTS (SELECT 1 FROM study_log_detail d WHERE d.problem_id = math_problems.problem_id)
  AND NOT EXISTS (SELECT 1 FROM ai_coaching_log a WHERE a.problem_id = math_problems.problem_id)
  AND NOT EXISTS (SELECT 1 FROM board b WHERE b.problem_id = math_problems.problem_id);

SET SQL_SAFE_UPDATES = 1;

-- [실행 후] 최종 문항 수 및 방금 수정된 샘플 검증
SELECT COUNT(*) AS after_problem_count FROM math_problems;

SELECT problem_id, problem_code, question_text
FROM math_problems
WHERE problem_code IN (
    'KMMLU_Math_train_5',
    'KMMLU_Math_train_9',
    'KMMLU_Math_test_10'
)
ORDER BY problem_id;