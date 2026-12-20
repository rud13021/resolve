-- ============================================================================
-- Re:Solve 문제 은행 & 개념 사전 일괄 정제 스크립트 (MySQL 8.4 / v2.4)
-- 사용법: MySQL Workbench에서 전체 실행 (멱등 스크립트 — 여러 번 실행해도 안전)
-- 구성:
--   [1~5] 3차 정제: OCR 오타, ⑤ 중복, KMMLU 여집합·행렬·거듭제곱(1~3자리) 위첨자
--   [6]   4차 정제: 수열 내 제곱·오타 선교정 + 수열 평문 아래첨자(a/b/S) 일괄 보정
--   [7]   4~5차 정제: S3/MMMLU 보기 깨짐·$ 누락·날짜 오염 복원 + HTML 오인·좌표 오타·소수점 OCR 공백 교정
--   [8]   비표준 LaTeX 매크로(\differentialD -> \mathrm{d}) 표준화
--   [9]   정답 문항 오답노트 오등록 정리
--   [10]  이미지 의존·조건 누락·출제 오류·파손 불량 문항 FK 보호 안전 삭제
--   [11]  6차 정제(v2.4): KMMLU 누락 위·아래첨자 7건 + MMMLU(대학수학·고등심화) ASCII 수식 KaTeX 정제
-- ============================================================================

USE resolve_db;

SET SQL_SAFE_UPDATES = 0;

-- [실행 전] 현재 전체 문항 수 확인
SELECT COUNT(*) AS before_problem_count FROM math_problems;

-- ============================================================================
-- [1] 본문 OCR 오타 일괄 교정
-- ============================================================================
UPDATE math_problems
SET question_text = REPLACE(
                        REPLACE(
                            REPLACE(
                                REPLACE(question_text, '옿지', '옳지'),
                            '앝은', '않은'),
                        '올지 않은', '옳지 않은'),
                    'qkswlfmadl', '반지름이')
WHERE question_text REGEXP '옿지|앝은|올지 않은|qkswlfmadl';

-- ============================================================================
-- [2] 객관식 보기 '⑤ ... / ⑤ ...' 중복 제거
-- ============================================================================
UPDATE math_problems
SET choices = TRIM(TRAILING ' /' FROM REGEXP_REPLACE(choices, '(⑤[^⑤]+)[[:space:]]*/?[[:space:]]*⑤.*$', '$1'))
WHERE choices REGEXP '⑤.*⑤';

-- ============================================================================
-- [3] KMMLU 집합·여사건 평문 여집합 표기 보정 (Ac -> Aᶜ, Bc -> Bᶜ, )c -> )ᶜ)
-- ============================================================================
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

-- ============================================================================
-- [4] KMMLU 개별 오타 및 행렬 지수·역행렬 표기 보정
-- ============================================================================
UPDATE math_problems
SET question_text = REPLACE(question_text, 'A2+(3A-1)2', 'A²+(3A⁻¹)²')
WHERE problem_code = 'KMMLU_Math_test_187';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'A2+B2', 'A²+B²')
WHERE problem_code = 'KMMLU_Math_test_208';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'B)1,2)', 'B(1,2)')
WHERE problem_code = 'KMMLU_Math_test_10';

-- ============================================================================
-- [5] KMMLU 평문 거듭제곱(1~3자리 지수) 위첨자 일괄 보정 (LaTeX 미포함 한정)
-- ============================================================================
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
      '수열|등차|등비|첫째항|일반항|귀납적',
      'c'
  )
  AND NOT REGEXP_LIKE(
      CONCAT(question_text, ' ', IFNULL(choices, '')),
      '(?<![a-zA-Z])[abckrpq][01](?![0-9])',
      'c'
  );

-- 5-4) 두~세 자리 지수의 후속 숫자(0~9) 위첨자 연쇄 변환 (x¹1 -> x¹¹, x¹⁰0 -> x¹⁰⁰)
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

-- 3자리 지수(예: x¹⁰0 -> x¹⁰⁰) 마무리 변환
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

-- ============================================================================
-- [6] 4차 정제: KMMLU 수열 제곱/오타 선교정 + 수열 평문 아래첨자 일괄 보정
-- ============================================================================
-- 6-1) 수학적 검산 기반 예외 선교정 (a₂² vs a₂₂ 충돌 및 등호 누락·지수 혼재 방지)
UPDATE math_problems
SET question_text = REPLACE(question_text, '2n2-n', '2n²-n')
WHERE problem_code = 'KMMLU_Math_test_155';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'r2+1', 'r²+1')
WHERE problem_code = 'KMMLU_Math_test_218';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, 'S4 - S2 = a22', 'S₄ - S₂ = a₂²'), 'n제항', '제n항')
WHERE problem_code = 'KMMLU_Math_test_294';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'a1=1, a22,', 'a₁=1, a₂=2,')
WHERE problem_code = 'KMMLU_Math_train_17';

UPDATE math_problems
SET question_text = REPLACE(question_text, '2m×3n', '2ᵐ×3ⁿ')
WHERE problem_code = 'KMMLU_Math_test_45';

-- 6-2) 수열 {an} / an / a1 신호가 있는 문항의 a 아래첨자 변환
UPDATE math_problems
SET question_text = REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(
                              REGEXP_REPLACE(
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
                                                    '(?<![a-zA-Z])an\\+([0-9])', 'aₙ₊$1', 1, 0, 'c'),
                                                  '(?<![a-zA-Z])an-([0-9])', 'aₙ₋$1', 1, 0, 'c'),
                                                '(?<![a-zA-Z])ak\\+([0-9])', 'aₖ₊$1', 1, 0, 'c'),
                                              '(?<![a-zA-Z])ak-([0-9])', 'aₖ₋$1', 1, 0, 'c'),
                                            '(?<![a-zA-Z])an(?![a-zA-Z0-9])', 'aₙ', 1, 0, 'c'),
                                          '(?<![a-zA-Z])ak(?![a-zA-Z0-9])', 'aₖ', 1, 0, 'c'),
                                        '(?<![a-zA-Z])a0', 'a₀', 1, 0, 'c'),
                                      '(?<![a-zA-Z])a1', 'a₁', 1, 0, 'c'),
                                    '(?<![a-zA-Z])a2', 'a₂', 1, 0, 'c'),
                                  '(?<![a-zA-Z])a3', 'a₃', 1, 0, 'c'),
                                '(?<![a-zA-Z])a4', 'a₄', 1, 0, 'c'),
                              '(?<![a-zA-Z])a5', 'a₅', 1, 0, 'c'),
                            '(?<![a-zA-Z])a6', 'a₆', 1, 0, 'c'),
                          '(?<![a-zA-Z])a7', 'a₇', 1, 0, 'c'),
                        '(?<![a-zA-Z])a8', 'a₈', 1, 0, 'c'),
                      '(?<![a-zA-Z])a9', 'a₉', 1, 0, 'c')
WHERE problem_code LIKE 'KMMLU_%'
  AND question_text NOT LIKE '%$%'
  AND REGEXP_LIKE(question_text, '수열|등차|등비|첫째항|일반항|귀납적', 'c')
  AND REGEXP_LIKE(question_text, '\\{a[nk]\\}|(?<![a-zA-Z])a(n[+-][0-9]|n(?![a-zA-Z])|[01](?![0-9]))', 'c');

-- 6-3) 수열 {bn} / bn / b1 신호가 있는 문항의 b 아래첨자 변환
UPDATE math_problems
SET question_text = REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(
                              REGEXP_REPLACE(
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
                                                    '(?<![a-zA-Z])bn\\+([0-9])', 'bₙ₊$1', 1, 0, 'c'),
                                                  '(?<![a-zA-Z])bn-([0-9])', 'bₙ₋$1', 1, 0, 'c'),
                                                '(?<![a-zA-Z])bk\\+([0-9])', 'bₖ₊$1', 1, 0, 'c'),
                                              '(?<![a-zA-Z])bk-([0-9])', 'bₖ₋$1', 1, 0, 'c'),
                                            '(?<![a-zA-Z])bn(?![a-zA-Z0-9])', 'bₙ', 1, 0, 'c'),
                                          '(?<![a-zA-Z])bk(?![a-zA-Z0-9])', 'bₖ', 1, 0, 'c'),
                                        '(?<![a-zA-Z])b0', 'b₀', 1, 0, 'c'),
                                      '(?<![a-zA-Z])b1', 'b₁', 1, 0, 'c'),
                                    '(?<![a-zA-Z])b2', 'b₂', 1, 0, 'c'),
                                  '(?<![a-zA-Z])b3', 'b₃', 1, 0, 'c'),
                                '(?<![a-zA-Z])b4', 'b₄', 1, 0, 'c'),
                              '(?<![a-zA-Z])b5', 'b₅', 1, 0, 'c'),
                            '(?<![a-zA-Z])b6', 'b₆', 1, 0, 'c'),
                          '(?<![a-zA-Z])b7', 'b₇', 1, 0, 'c'),
                        '(?<![a-zA-Z])b8', 'b₈', 1, 0, 'c'),
                      '(?<![a-zA-Z])b9', 'b₉', 1, 0, 'c')
WHERE problem_code LIKE 'KMMLU_%'
  AND question_text NOT LIKE '%$%'
  AND REGEXP_LIKE(question_text, '수열|등차|등비|첫째항|일반항|귀납적', 'c')
  AND REGEXP_LIKE(question_text, '\\{b[nk]\\}|(?<![a-zA-Z])b(n[+-][0-9]|n(?![a-zA-Z])|[01](?![0-9]))', 'c');

-- 6-4) 합 수열 Sn / S1 신호가 있는 문항의 S 아래첨자 변환
UPDATE math_problems
SET question_text = REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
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
                                              '(?<![a-zA-Z])Sn\\+([0-9])', 'Sₙ₊$1', 1, 0, 'c'),
                                            '(?<![a-zA-Z])Sn-([0-9])', 'Sₙ₋$1', 1, 0, 'c'),
                                          '(?<![a-zA-Z])Sn(?![a-zA-Z0-9])', 'Sₙ', 1, 0, 'c'),
                                        '(?<![a-zA-Z])S0', 'S₀', 1, 0, 'c'),
                                      '(?<![a-zA-Z])S1', 'S₁', 1, 0, 'c'),
                                    '(?<![a-zA-Z])S2', 'S₂', 1, 0, 'c'),
                                  '(?<![a-zA-Z])S3', 'S₃', 1, 0, 'c'),
                                '(?<![a-zA-Z])S4', 'S₄', 1, 0, 'c'),
                              '(?<![a-zA-Z])S5', 'S₅', 1, 0, 'c'),
                            '(?<![a-zA-Z])S6', 'S₆', 1, 0, 'c'),
                          '(?<![a-zA-Z])S7', 'S₇', 1, 0, 'c'),
                        '(?<![a-zA-Z])S8', 'S₈', 1, 0, 'c'),
                      '(?<![a-zA-Z])S9', 'S₉', 1, 0, 'c')
WHERE problem_code LIKE 'KMMLU_%'
  AND question_text NOT LIKE '%$%'
  AND REGEXP_LIKE(question_text, '수열|등차|등비|첫째항|일반항|귀납적', 'c')
  AND REGEXP_LIKE(question_text, '(?<![a-zA-Z])S(n[+-][0-9]|n(?![a-zA-Z])|[01](?![0-9]))', 'c');

-- 6-5) 아래첨자 뒤 후속 숫자 연쇄 변환 (a₁0 -> a₁₀, a₁2 -> a₁₂, aₙ₊2 -> aₙ₊₂)
UPDATE math_problems
SET question_text = REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(
                              REGEXP_REPLACE(
                                REGEXP_REPLACE(
                                  REGEXP_REPLACE(
                                    REGEXP_REPLACE(
                                      REGEXP_REPLACE(question_text,
                                        '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])0', '$1₀', 1, 0, 'c'),
                                      '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])1', '$1₁', 1, 0, 'c'),
                                    '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])2', '$1₂', 1, 0, 'c'),
                                  '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])3', '$1₃', 1, 0, 'c'),
                                '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])4', '$1₄', 1, 0, 'c'),
                              '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])5', '$1₅', 1, 0, 'c'),
                            '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])6', '$1₆', 1, 0, 'c'),
                          '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])7', '$1₇', 1, 0, 'c'),
                        '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])8', '$1₈', 1, 0, 'c'),
                      '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])9', '$1₉', 1, 0, 'c')
WHERE problem_code LIKE 'KMMLU_%'
  AND question_text NOT LIKE '%$%'
  AND question_text REGEXP '[₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋][0-9]';

-- 2자리 이상 복합 첨자(예: aₙ₊₁0 -> aₙ₊₁₀) 마무리 변환
UPDATE math_problems
SET question_text = REGEXP_REPLACE(
                      REGEXP_REPLACE(
                        REGEXP_REPLACE(
                          REGEXP_REPLACE(
                            REGEXP_REPLACE(
                              REGEXP_REPLACE(
                                REGEXP_REPLACE(
                                  REGEXP_REPLACE(
                                    REGEXP_REPLACE(
                                      REGEXP_REPLACE(question_text,
                                        '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])0', '$1₀', 1, 0, 'c'),
                                      '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])1', '$1₁', 1, 0, 'c'),
                                    '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])2', '$1₂', 1, 0, 'c'),
                                  '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])3', '$1₃', 1, 0, 'c'),
                                '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])4', '$1₄', 1, 0, 'c'),
                              '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])5', '$1₅', 1, 0, 'c'),
                            '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])6', '$1₆', 1, 0, 'c'),
                          '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])7', '$1₇', 1, 0, 'c'),
                        '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])8', '$1₈', 1, 0, 'c'),
                      '([₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋])9', '$1₉', 1, 0, 'c')
WHERE problem_code LIKE 'KMMLU_%'
  AND question_text NOT LIKE '%$%'
  AND question_text REGEXP '[₀₁₂₃₄₅₆₇₈₉ₙₖ₊₋][0-9]';

-- ============================================================================
-- [7] 4~5차 정제: 보기 깨짐 · $ 누락 · 날짜 오염 · HTML 오인 · 소수점 공백 교정
-- ============================================================================
-- 7-1) S3 보기 $ 짝 깨짐 · HTML 잔여 태그 · 중복 수식 · 누락 숫자 교정
UPDATE math_problems
SET choices = '① 11분 / ② 13분 / ③ 15분 / ④ 17분 / ⑤ 18분'
WHERE problem_code = 'S3_중등_1_020058';

UPDATE math_problems
SET choices = '① $1\\%$ / ② $3\\%$ / ③ $4\\%$ / ④ $5\\%$ / ⑤ $8\\%$'
WHERE problem_code = 'S3_중등_1_020154';

UPDATE math_problems
SET choices = '① $43<x<52$ / ② $44<x<52$ / ③ $44 \\leq x < 52$ / ④ $44 \\leq x \\leq 52$ / ⑤ $44 \\leq x<53$'
WHERE problem_code = 'S3_중등_1_020166';

UPDATE math_problems
SET choices = '① $350$/$700$/$175$ / ② $350$/$675$/$175$ / ③ $337.5$/$675$/$168.75$ / ④ $337.5$/$700$/$168.75$ / ⑤ $350$/$675$/$175$'
WHERE problem_code = 'S3_중등_2_019249';

UPDATE math_problems
SET choices = REPLACE(choices, ' $. $', '')
WHERE problem_code IN ('S3_중등_2_019282', 'S3_고등_1_020523');

UPDATE math_problems
SET choices = '① $x=-1$ 또는 $x=-9$ / ② $x=1$ 또는 $x=9$ / ③ $x=1$ 또는 $x=-9$ / ④ $x=-1$ 또는 $x=9$ / ⑤ $x=9$ 또는 $x=1$'
WHERE problem_code = 'S3_중등_3_015396';

UPDATE math_problems
SET choices = '① $x^{2}-4 y^{2}+2 x-2 y$ / ② $x^{2}-4 y^{2}-2 x+2 y$ / ③ $x^{2}+4 y^{2}+2 x+2 y$ / ④ $x^{2}-4 y^{2}+2 x+2 y$ / ⑤ $x^{2}-4 y^{2}-2 x-2 y$'
WHERE problem_code = 'S3_중등_3_015418';

UPDATE math_problems
SET choices = '① $-15 x y(x-2 y)$ / ② $-15 x y(x+2 y)$ / ③ $15 x y(x+2 y)$ / ④ $-x y(15 x-30 y)$ / ⑤ $15 x y(2 x-y)$'
WHERE problem_code = 'S3_중등_3_015493';

UPDATE math_problems
SET choices = '① 1 / ② 2 / ③ 3 / ④ 4 / ⑤ 5'
WHERE problem_code = 'S3_중등_3_015682';

UPDATE math_problems
SET choices = '① 16 / ② 40 / ③ 20 / ④ 22 / ⑤ 50'
WHERE problem_code = 'S3_고등_1_020480';

UPDATE math_problems
SET choices = '① $x^{2}-2 x-17=0$ / ② $x^{2}+2 x+17=0$ / ③ $x^{2}-2 x+17=0$ / ④ $x^{2}+2 x-17=0$'
WHERE problem_code = 'S3_고등_1_020522';

UPDATE math_problems
SET choices = '① $x=0, x=3$ / ② $x=0, x=-3$ / ③ $x=3, x=-3$ / ④ $x=3, x=1$ / ⑤ $x=1, x=-1$'
WHERE problem_code = 'S3_중등_3_015382';

-- 빈 보기 번호 토큰 일괄 제거 (예: '① 6 / ② / ② 9' -> '① 6 / ② 9')
UPDATE math_problems
SET choices = REGEXP_REPLACE(choices, ' / [①②③④⑤](?= / |$)', '')
WHERE choices REGEXP ' / [①②③④⑤]( / |$)';

-- 7-2) MMMLU high_school_mathematics 평문 LaTeX 보기 43건 $ 자동 감싸기 + 중괄호 오타 1건 교정
UPDATE math_problems
SET choices = REPLACE(choices, '\\frac{\\sqrt{2465}{9}', '\\frac{\\sqrt{2465}}{9}')
WHERE problem_code = 'MMMLU_high_school_mathematics_4283';

UPDATE math_problems
SET choices = REPLACE(
    REGEXP_REPLACE(
        choices,
        '([①②③④⑤][[:space:]]+)([^/]*\\\\[^/]*?)(?=[[:space:]]*(?:/|$))',
        '$1@@$2@@'
    ),
    '@@',
    '$'
)
WHERE problem_code LIKE 'MMMLU_high_school_mathematics_%'
  AND choices IS NOT NULL
  AND choices NOT LIKE '%$%'
  AND INSTR(choices, '\\') > 0;

-- 7-3) MMMLU college_mathematics 기호 오타 + 엑셀 날짜 오염 보기 8건 분수 원복
UPDATE math_problems
SET choices = REPLACE(choices, '\\in', '∈')
WHERE problem_code = 'MMMLU_college_mathematics_1145';

UPDATE math_problems
SET choices = '① 2/69 / ② 1/30 / ③ 2/23 / ④ 12/125'
WHERE problem_code = 'MMMLU_college_mathematics_1100';

UPDATE math_problems
SET choices = '① 1/64 / ② 15/64 / ③ 1/4 / ④ 3/8'
WHERE problem_code = 'MMMLU_college_mathematics_1107';

UPDATE math_problems
SET choices = '① 2/81 / ② 1/18 / ③ 2/27 / ④ 1/9'
WHERE problem_code = 'MMMLU_college_mathematics_1119';

UPDATE math_problems
SET choices = '① 1/2 / ② 1 / ③ sqrt(2) / ④ pi'
WHERE problem_code = 'MMMLU_college_mathematics_1123';

UPDATE math_problems
SET choices = '① 3 / ② pi / ③ 3pi / ④ 3/2'
WHERE problem_code = 'MMMLU_college_mathematics_1143';

UPDATE math_problems
SET choices = '① 1/4 / ② 1/3 / ③ 1/2 / ④ 2/3'
WHERE problem_code = 'MMMLU_college_mathematics_1159';

UPDATE math_problems
SET choices = '① 1/2 / ② 7/12 / ③ 5/8 / ④ 2/3'
WHERE problem_code = 'MMMLU_college_mathematics_1188';

UPDATE math_problems
SET choices = '① 0 / ② 1/4 / ③ sqrt(2)/4 / ④ 1/sqrt(2)'
WHERE problem_code = 'MMMLU_college_mathematics_1189';

-- 7-4) 동일 번호 보기 중복(① X / ① X) · 끝 슬래시 · HWP 깨짐 문자(U+E000~U+F8FF) 일괄 정리
UPDATE math_problems
SET choices = REGEXP_REPLACE(
    choices,
    '([①②③④⑤][^/]*?)[[:space:]]*/[[:space:]]*\\1(?=[[:space:]]*(?:/|$))',
    '$1'
)
WHERE choices REGEXP '([①②③④⑤][^/]*?)[[:space:]]*/[[:space:]]*\\1(?=[[:space:]]*(?:/|$))';

UPDATE math_problems
SET choices = TRIM(REGEXP_REPLACE(choices, '[[:space:]]*/[[:space:]]*$', ''))
WHERE choices REGEXP '[[:space:]]*/[[:space:]]*$';

UPDATE math_problems
SET question_text = REGEXP_REPLACE(question_text, '[\\uE000-\\uF8FF]', ''),
    choices = CASE
        WHEN choices IS NOT NULL THEN REGEXP_REPLACE(choices, '[\\uE000-\\uF8FF]', '')
        ELSE choices
    END
WHERE question_text REGEXP '[\\uE000-\\uF8FF]'
   OR (choices IS NOT NULL AND choices REGEXP '[\\uE000-\\uF8FF]');

UPDATE math_problems
SET choices = REPLACE(choices, '① 2-', '① -2')
WHERE problem_code = 'KMMLU_Math_test_50';

UPDATE math_problems
SET choices = REPLACE(choices, '⑤ 10 10', '⑤ 10')
WHERE problem_code = 'S3_중등_3_015696';

-- 7-5) 본문 HTML 태그 오인 방어 (생성 부분군 <p> -> ⟨p⟩, 공백 없는 부등호 보정)
UPDATE math_problems
SET question_text = REPLACE(question_text, '<p>', '⟨p⟩')
WHERE problem_code = 'MMMLU_abstract_algebra_1';

UPDATE math_problems
SET question_text = REPLACE(question_text, '0≤a≤b<c<12', '0 ≤ a ≤ b < c < 12')
WHERE problem_code = 'KMMLU_Math_test_135';

-- 7-6) [v2.3] 수식 내 공백 없는 '<b' 패턴 HTML 태그 오인 방어 (5건)
UPDATE math_problems
SET question_text = REPLACE(question_text, 'x<b$', 'x < b$')
WHERE problem_code IN (
    'S3_중등_1_020160',
    'S3_중등_1_020163',
    'S3_중등_1_020168',
    'S3_중등_1_020169'
);

UPDATE math_problems
SET question_text = REPLACE(question_text, '$a<b$', '$a < b$')
WHERE problem_code = 'MMMLU_high_school_mathematics_4232';

-- 7-7) [v2.3] KMMLU 3차원 좌표 쉼표 오타 단독 교정 (A(1. 0, -1) -> A(1, 0, -1))
UPDATE math_problems
SET question_text = REPLACE(question_text, 'A(1. 0, -1)', 'A(1, 0, -1)')
WHERE problem_code = 'KMMLU_Math_test_253';

-- 7-8) [v2.3] 객관식 보기(choices) 소수점 OCR 공백 제거 (22건 검증 완료, 9. 8 -> 9.8)
UPDATE math_problems
SET choices = REGEXP_REPLACE(choices, '([0-9])\\. ([0-9])', '$1.$2')
WHERE problem_id > 0
  AND choices IS NOT NULL
  AND choices REGEXP '[0-9]\\. [0-9]';

-- 7-9) [v2.3] AI Hub(S3) 본문(question_text) 소수점 OCR 공백 제거
UPDATE math_problems
SET question_text = REGEXP_REPLACE(question_text, '([0-9])\\. ([0-9])', '$1.$2')
WHERE problem_id > 0
  AND problem_code LIKE 'S3_%'
  AND question_text REGEXP '[0-9]\\. [0-9]';

-- ============================================================================
-- [8] 비표준 LaTeX 매크로(\differentialD -> \mathrm{d}) 일괄 표준화
-- ============================================================================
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

-- ============================================================================
-- [9] 정답 문항이 오답노트로 잘못 등록된 기존 테스트 레코드 정리
-- ============================================================================
UPDATE study_log_detail
SET is_wrong_note = 0
WHERE is_correct = 1
  AND is_wrong_note = 1;

-- ============================================================================
-- [10] 이미지 필수 · 조건 누락 · 출제 오류 · 보기 파손 불량 문항 안전 삭제
--      (이미 풀이/AI로그/게시글에 참조된 문항은 FK 보호를 위해 자동 제외)
-- ============================================================================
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
    OR problem_code IN (
        'KMMLU_Math_train_6',
        'KMMLU_Math_test_12',
        'KMMLU_Math_test_61',
        'KMMLU_Math_test_142',
        'S3_중등_2_019139'
    )
)
  AND NOT EXISTS (SELECT 1 FROM study_log_detail d WHERE d.problem_id = math_problems.problem_id)
  AND NOT EXISTS (SELECT 1 FROM ai_coaching_log a WHERE a.problem_id = math_problems.problem_id)
  AND NOT EXISTS (SELECT 1 FROM board b WHERE b.problem_id = math_problems.problem_id);

-- ============================================================================
-- [11] 6차 정제(v2.4): KMMLU 누락 위·아래첨자 7건 & MMMLU ASCII 수식 KaTeX 정제
-- ============================================================================
-- 11-1) KMMLU 평문 누락 위·아래첨자 7건 개별 정제
UPDATE math_problems
SET question_text = REPLACE(question_text, '+4m2+', '+4m²+')
WHERE problem_code = 'KMMLU_Math_test_67'
  AND question_text LIKE '%+4m2+%';

UPDATE math_problems
SET question_text = REPLACE(
        REPLACE(
            REPLACE(question_text, 'log3(', 'log₃('),
            '-n3 ', '-n³ '
        ),
        '15n2 ', '15n² '
    )
WHERE problem_code = 'KMMLU_Math_dev_2'
  AND question_text LIKE '%log3(-n3%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
        question_text,
        'a10', 'a₁₀'),
        'a0', 'a₀'),
        'a1', 'a₁'),
        'a2', 'a₂'),
        'a4', 'a₄'),
        'a6', 'a₆'),
        'a8', 'a₈'),
        'a9', 'a₉')
WHERE problem_code = 'KMMLU_Math_train_60'
  AND question_text LIKE '%a10%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
        question_text,
        'ak(', 'aₖ('),
        'a1', 'a₁'),
        'a2', 'a₂'),
        'a3', 'a₃'),
        'a4', 'a₄'),
        'a5', 'a₅')
WHERE problem_code = 'KMMLU_Math_test_19'
  AND question_text LIKE '%a1≤a2%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, 'm1', 'm₁'), 'm2', 'm₂')
WHERE problem_code = 'KMMLU_Math_test_201'
  AND question_text LIKE '%m1, m2%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(
        question_text,
        'a0', 'a₀'),
        'a1', 'a₁'),
        'a2', 'a₂'),
        'a3', 'a₃')
WHERE problem_code = 'KMMLU_Math_test_205'
  AND question_text LIKE '%a0+a1x%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(
        question_text,
        'a1', 'a₁'),
        'a2', 'a₂'),
        'b1', 'b₁'),
        'b2', 'b₂')
WHERE problem_code = 'KMMLU_Math_test_246'
  AND question_text LIKE '%a1x + b1%';

-- 11-2) MMMLU 화폐 달러($) 기호 KaTeX 오인 방어 (#1656)
UPDATE math_problems
SET question_text = REPLACE(
        REPLACE(question_text, '$4000', '4,000달러'),
        '320*e^(0.08t)', '$320e^{0.08t}$'
    ),
    choices = REPLACE(REPLACE(REPLACE(REPLACE(
        choices,
        '$4,902', '4,902달러'),
        '$8,902', '8,902달러'),
        '$7,122', '7,122달러'),
        '$12,902', '12,902달러')
WHERE problem_code = 'MMMLU_high_school_mathematics_4389'
  AND question_text LIKE '%$4000%';

-- 11-2-b) MMMLU 화폐 달러($) · 이스케이프(\$) · 퍼센트(%) KaTeX 충돌 7건 & KMMLU R3 보정
UPDATE math_problems
SET question_text = REPLACE(question_text, '공간 R3의', '공간 R³의')
WHERE problem_code = 'KMMLU_Math_test_253'
  AND question_text LIKE '%공간 R3의%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '$325.00', '325.00달러'),
    choices = REPLACE(REPLACE(REPLACE(REPLACE(
        choices,
        '$227.50', '227.50달러'),
        '$234.00', '234.00달러'),
        '$286.00', '286.00달러'),
        '$290.00', '290.00달러')
WHERE problem_code = 'MMMLU_high_school_mathematics_4362'
  AND question_text LIKE '%$325.00%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(
        question_text,
        '$ 15 % $', '$15\\%$'),
        '$ 8.25 % $', '$8.25\\%$'),
        '$ \\$60 $', '60달러')
WHERE problem_code = 'MMMLU_high_school_mathematics_4371'
  AND question_text LIKE '%\\$60%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '$20,000', '20,000달러'),
    choices = REPLACE(REPLACE(REPLACE(REPLACE(
        choices,
        '$24,200', '24,200달러'),
        '$24,000', '24,000달러'),
        '$22,000', '22,000달러'),
        '$4,000', '4,000달러')
WHERE problem_code = 'MMMLU_high_school_mathematics_4404'
  AND question_text LIKE '%$20,000%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '$\\$1.00$달러', '1.00달러')
WHERE problem_code = 'MMMLU_high_school_mathematics_4454'
  AND question_text LIKE '%\\$1.00%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '$\\$ 9.24$', '9.24달러')
WHERE problem_code = 'MMMLU_high_school_mathematics_4464'
  AND question_text LIKE '%\\$ 9.24%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(
        question_text,
        '$800,000', '800,000달러'),
        '$250', '250달러'),
        '$400', '400달러')
WHERE problem_code = 'MMMLU_high_school_mathematics_4482'
  AND question_text LIKE '%$800,000%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '$\\$10,\\!000$', '10,000달러')
WHERE problem_code = 'MMMLU_high_school_mathematics_4493'
  AND INSTR(question_text, '$\\$10,\\!000$') > 0;

-- 11-3) MMMLU 복합 수식·이중 첨자·원본 오타 개별 정제 (일괄 변환 전 선교정)
UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(
        question_text,
        'x_1 = 1', '$x_1 = 1$'),
        'x_(n+1) = sqrt(3+2x_n)', '$x_{n+1} = \\sqrt{3+2x_n}$'),
        '{x_n}', '$\\{x_n\\}$'),
        'lim x_n', '$\\lim x_n$')
WHERE problem_code = 'MMMLU_college_mathematics_1115'
  AND question_text LIKE '%x_(n+1)%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
        question_text,
        '{s_n}', '$\\{s_n\\}$'),
        '{t_n}', '$\\{t_n\\}$'),
        'lim_n→∞ s_n = s', '$\\lim_{n\\to\\infty} s_n = s$'),
        'lim_n→∞ tn = t', '$\\lim_{n\\to\\infty} t_n = t$'),
        'lim_n→∞ s_nt_n = st', '$\\lim_{n\\to\\infty} s_n t_n = st$')
WHERE problem_code = 'MMMLU_college_mathematics_1120'
  AND question_text LIKE '%lim_n→∞%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(
        question_text,
        '∑|a_i|', '$\\sum |a_i|$'),
        '∑ a_i = 2', '$\\sum a_i = 2$'),
        '∑ a_i_k = 4', '$\\sum a_{i_k} = 4$'),
        'a_i_k', '$a_{i_k}$')
WHERE problem_code = 'MMMLU_college_mathematics_1134'
  AND question_text LIKE '%a_i_k%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(
        question_text,
        '𝑛×𝑛n×n', '$n \\times n$'),
        '무엇입니?', '무엇입니까?'),
        'A^2', '$A^{2}$')
WHERE problem_code = 'MMMLU_college_mathematics_1139'
  AND question_text LIKE '%𝑛×𝑛n×n%';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'x^(log y) = y^log', '$x^{\\log y} = y^{\\log x}$')
WHERE problem_code = 'MMMLU_college_mathematics_1146'
  AND question_text LIKE '%x^(log y)%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '10^(10^(10))', '$10^{10^{10}}$')
WHERE problem_code = 'MMMLU_college_mathematics_1165'
  AND question_text LIKE '%10^(10^(10))%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(
        question_text,
        '(ab)^{-2} = b^{-2}a^{-2}', '$(ab)^{-2} = b^{-2}a^{-2}$'),
        '(ab)^n = a^nb^n', '$(ab)^n = a^n b^n$')
WHERE problem_code = 'MMMLU_abstract_algebra_75'
  AND question_text NOT LIKE '%$%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '(ab)^-1 = a^-1b^-1', '$(ab)^{-1} = a^{-1}b^{-1}$')
WHERE problem_code = 'MMMLU_abstract_algebra_31'
  AND question_text NOT LIKE '%$%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(
        question_text,
        '(Z_{10} , +, x)', '$(\\mathbb{Z}_{10}, +, \\times)$'),
        'Z_{10}', '$\\mathbb{Z}_{10}$')
WHERE problem_code = 'MMMLU_college_mathematics_1101'
  AND question_text NOT LIKE '%$%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(
        question_text,
        'A^2', '$A^{2}$'),
        'A^(-1)', '$A^{-1}$')
WHERE problem_code = 'MMMLU_college_mathematics_1116'
  AND question_text NOT LIKE '%$%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '||x||_p', '$\\|x\\|_p$')
WHERE problem_code = 'MMMLU_college_mathematics_1147'
  AND question_text NOT LIKE '%$%';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'A = A^(-1)', '$A = A^{-1}$')
WHERE problem_code = 'MMMLU_college_mathematics_1173'
  AND question_text NOT LIKE '%$%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '3^(x – 3) + 10 = 19', '$3^{x-3} + 10 = 19$')
WHERE problem_code = 'MMMLU_high_school_mathematics_4294'
  AND question_text NOT LIKE '%$%';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'f (x) = xe^{–x}', '$f(x) = xe^{-x}$')
WHERE problem_code = 'MMMLU_high_school_mathematics_4467'
  AND question_text NOT LIKE '%$%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '(Z_11 x Z_15)/(<1, 1>)', '$(\\mathbb{Z}_{11} \\times \\mathbb{Z}_{15})/\\langle (1, 1) \\rangle$')
WHERE problem_code = 'MMMLU_abstract_algebra_12'
  AND question_text NOT LIKE '%$%';

-- 단위(cm^3) 오변환 방지 & 깨진 보기 문구·중괄호 누락 선교정
UPDATE math_problems
SET question_text = REPLACE(question_text, 'cm^3', 'cm³')
WHERE problem_code = 'MMMLU_college_mathematics_1166'
  AND question_text LIKE '%cm^3%';

UPDATE math_problems
SET choices = REPLACE(choices, 'in H a^-1', 'H의 a^-1')
WHERE problem_code = 'MMMLU_abstract_algebra_67'
  AND choices LIKE '%in H a^-1%';

UPDATE math_problems
SET choices = REPLACE(choices, 'x^11', 'x^{11}')
WHERE problem_code = 'MMMLU_high_school_mathematics_4370'
  AND choices LIKE '%x^11%';

-- 중첩 괄호·다항식 보기 전체 $ 래핑 (#1433, #1637)
UPDATE math_problems
SET choices = REGEXP_REPLACE(choices, '([①②③④⑤])[[:space:]]*(.+?)(?=[[:space:]]*/[[:space:]]*[①②③④⑤]|$)', '$1 \\$$2\\$')
WHERE problem_code IN ('MMMLU_college_mathematics_1131', 'MMMLU_high_school_mathematics_4370')
  AND choices NOT LIKE '%$%';

-- 분수 지수·괄호 지수·무리수 분수 보기 개별 교정 (#1404, #1415, #1459, #1485, #1490, #1608)
UPDATE math_problems
SET choices = REPLACE(REPLACE(choices, '12^(1/7)', '$12^{1/7}$'), '7^(1/12)', '$7^{1/12}$')
WHERE problem_code = 'MMMLU_high_school_mathematics_4341'
  AND choices NOT LIKE '%$%';

UPDATE math_problems
SET choices = REPLACE(REPLACE(REPLACE(REPLACE(
        choices,
        '20!/2^(10)', '$20!/2^{10}$'),
        '10!/2^9', '$10!/2^{9}$'),
        '10^(20) - 2^(10)', '$10^{20} - 2^{10}$'),
        '10^(20) - 100', '$10^{20} - 100$')
WHERE problem_code = 'MMMLU_college_mathematics_1157'
  AND choices NOT LIKE '%$%';

UPDATE math_problems
SET choices = REPLACE(choices, '1/(2*sqrt(2))', '$\\frac{1}{2\\sqrt{2}}$')
WHERE problem_code = 'MMMLU_college_mathematics_1102'
  AND choices LIKE '%1/(2*sqrt(2))%';

UPDATE math_problems
SET choices = REPLACE(choices, '-1/(4sqrt(2))', '$-\\frac{1}{4\\sqrt{2}}$')
WHERE problem_code = 'MMMLU_college_mathematics_1113'
  AND choices LIKE '%-1/(4sqrt(2))%';

UPDATE math_problems
SET choices = REPLACE(choices, 'a + b * sqrt(2)', '$a + b\\sqrt{2}$')
WHERE problem_code = 'MMMLU_college_mathematics_1184'
  AND choices LIKE '%a + b * sqrt(2)%';

UPDATE math_problems
SET choices = REPLACE(REPLACE(choices, 'sqrt(2)/4', '$\\frac{\\sqrt{2}}{4}$'), '1/sqrt(2)', '$\\frac{1}{\\sqrt{2}}$')
WHERE problem_code = 'MMMLU_college_mathematics_1189'
  AND choices LIKE '%sqrt(2)/4%';

-- 11-4) 나머지 MMMLU 평문 본문(question_text) 일괄 KaTeX 변환 (다자리 밑 포함)
UPDATE math_problems
SET question_text = REPLACE(
    REGEXP_REPLACE(
      REGEXP_REPLACE(
        REGEXP_REPLACE(
          REGEXP_REPLACE(
            REGEXP_REPLACE(
              question_text,
              '([0-9]+)[[:space:]]*\\*?[[:space:]]*sqrt\\(([0-9]+)\\)', '\\$$1\\\\sqrt{$2}\\$'
            ),
            'sqrt\\(([0-9]+)\\)', '\\$\\\\sqrt{$1}\\$'
          ),
          '(?<![a-zA-Z0-9$])([A-Za-z])_([0-9]+|[a-zA-Z])(?![a-zA-Z0-9_])', '\\$$1_{$2}\\$'
        ),
        '\\(([^()$^]+)\\)\\^(-?[0-9]+|[a-zA-Z])', '\\$($1)^{$2}\\$'
      ),
      '([0-9]+|[A-Za-zλ])\\^(-?[0-9]+|[a-zA-Z])', '\\$$1^{$2}\\$'
    ),
    '$*$', '\\cdot '
)
WHERE problem_code LIKE 'MMMLU_%'
  AND question_text NOT LIKE '%$%'
  AND question_text NOT LIKE '%\\[%'
  AND question_text REGEXP 'sqrt\\(|\\^|_[0-9a-zA-Z]';

-- 11-5) 나머지 MMMLU 평문 보기(choices) 일괄 KaTeX 변환
UPDATE math_problems
SET choices = REPLACE(
    REGEXP_REPLACE(
      REGEXP_REPLACE(
        REGEXP_REPLACE(
          REGEXP_REPLACE(
            REGEXP_REPLACE(
              choices,
              '([0-9]+)[[:space:]]*\\*?[[:space:]]*sqrt\\(([0-9]+)\\)', '\\$$1\\\\sqrt{$2}\\$'
            ),
            'sqrt\\(([0-9]+)\\)', '\\$\\\\sqrt{$1}\\$'
          ),
          '(?<![a-zA-Z0-9$])([A-Za-z])_([0-9]+|[a-zA-Z])(?![a-zA-Z0-9_])', '\\$$1_{$2}\\$'
        ),
        '\\(([^()$^]+)\\)\\^(-?[0-9]+|[a-zA-Z])', '\\$($1)^{$2}\\$'
      ),
      '([0-9]+|[A-Za-zλ])\\^(-?[0-9]+|[a-zA-Z])', '\\$$1^{$2}\\$'
    ),
    '* $\\sqrt{', '$\\sqrt{'
)
WHERE problem_code LIKE 'MMMLU_%'
  AND choices IS NOT NULL
  AND choices NOT LIKE '%$%'
  AND choices REGEXP 'sqrt\\(|\\^|_[0-9a-zA-Z]';

-- 11-6) 개별 분수 교정(#1404, #1415) 이후 같은 문항의 남은 sqrt 보기 마무리
UPDATE math_problems
SET choices = REGEXP_REPLACE(
      REGEXP_REPLACE(choices, '([0-9]+)[[:space:]]*\\*?[[:space:]]*sqrt\\(([0-9]+)\\)', '\\$$1\\\\sqrt{$2}\\$'),
      'sqrt\\(([0-9]+)\\)', '\\$\\\\sqrt{$1}\\$'
    )
WHERE problem_code IN ('MMMLU_college_mathematics_1102', 'MMMLU_college_mathematics_1113')
  AND choices LIKE '%sqrt(%';

SET SQL_SAFE_UPDATES = 1;

-- ============================================================================
-- [실행 후 검증] 최종 문항 수 · 학교급/영역 분포 · 주요 교정 샘플 · v2.4 0건 회귀 검증
-- ============================================================================
SELECT COUNT(*) AS after_problem_count FROM math_problems;

SELECT school, category, COUNT(*) AS cnt
FROM math_problems
GROUP BY school, category
ORDER BY school, category;

SELECT problem_id, problem_code, question_text
FROM math_problems
WHERE problem_code IN (
    'KMMLU_Math_train_5',
    'KMMLU_Math_train_9',
    'KMMLU_Math_test_10',
    'KMMLU_Math_train_80',
    'KMMLU_Math_test_155',
    'KMMLU_Math_test_294',
    'KMMLU_Math_train_17',
    'KMMLU_Math_test_253',
    'KMMLU_Math_dev_2',
    'KMMLU_Math_test_67',
    'KMMLU_Math_test_201'
)
ORDER BY problem_id;

SELECT problem_id, problem_code, question_text, choices, answer
FROM math_problems
WHERE problem_code IN (
    'S3_고등_1_020480',
    'S3_중등_1_020036',
    'S3_중등_1_020039',
    'S3_중등_1_020166',
    'S3_중등_3_015382',
    'MMMLU_abstract_algebra_0',
    'MMMLU_abstract_algebra_2',
    'MMMLU_abstract_algebra_71',
    'MMMLU_college_mathematics_1102',
    'MMMLU_college_mathematics_1115',
    'MMMLU_high_school_mathematics_4283',
    'MMMLU_high_school_mathematics_4389'
)
ORDER BY problem_id;

-- [v2.4 0건 회귀 검증] 기대 결과: 0 rows returned
SELECT problem_code, 'choices_broken' AS issue
FROM math_problems
WHERE choices IS NOT NULL
  AND (
      choices REGEXP '[①②③④⑤][[:space:]]*\\\\'
      OR (LENGTH(choices) - LENGTH(REPLACE(choices, '$', ''))) % 2 = 1
      OR choices LIKE '%</%'
      OR choices REGEXP '([①②③④⑤][^/]*?)[[:space:]]*/[[:space:]]*\\1(?=[[:space:]]*(?:/|$))'
      OR choices REGEXP '[\\uE000-\\uF8FF]'
      OR choices REGEXP '[0-9]\\. [0-9]'
  )
UNION ALL
SELECT problem_code, 'question_odd_dollar' AS issue
FROM math_problems
WHERE (LENGTH(question_text) - LENGTH(REPLACE(question_text, '$', ''))) % 2 = 1
UNION ALL
SELECT problem_code, 'raw_sqrt' AS issue
FROM math_problems
WHERE question_text LIKE '%sqrt(%'
   OR IFNULL(choices, '') LIKE '%sqrt(%'
UNION ALL
SELECT problem_code, 's3_question_decimal_space' AS issue
FROM math_problems
WHERE problem_code LIKE 'S3_%'
  AND question_text REGEXP '[0-9]\\. [0-9]'
UNION ALL
SELECT problem_code, 'html_lt_tag_risk' AS issue
FROM math_problems
WHERE question_text REGEXP '<[a-zA-Z]'
  AND question_text NOT REGEXP '<(table|tbody|thead|tr|td|th|div|span|br|p|sub|sup|b|i|strong|em|img|ul|ol|li)[ >]';