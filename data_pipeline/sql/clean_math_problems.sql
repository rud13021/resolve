-- ============================================================================
-- Re:Solve 문제 은행 & 개념 사전 일괄 정제 스크립트 (MySQL 8.4 / v2.5)
-- 사용법: MySQL Workbench에서 전체 실행 (멱등 스크립트 — 여러 번 실행해도 안전)
-- 구성:
--   [1~5] 3차 정제: OCR 오타, ⑤ 중복, KMMLU 여집합·행렬·거듭제곱(1~3자리) 위첨자
--   [6]   4차 정제: 수열 내 제곱·오타 선교정 + 수열 평문 아래첨자(a/b/S) 일괄 보정
--   [7]   4~5차 정제: S3/MMMLU 보기 깨짐·$ 누락·날짜 오염 복원 + HTML 오인·좌표 오타·소수점 OCR 공백 교정
--   [8]   비표준 LaTeX 매크로(\differentialD -> \mathrm{d}) 표준화
--   [9]   정답 문항 오답노트 오등록 정리
--   [10]  이미지 의존·조건 누락·출제 오류·파손 불량 문항 FK 보호 안전 삭제
--   [11]  6차 정제(v2.4): KMMLU 누락 위·아래첨자 7건 + MMMLU(대학수학·고등심화) ASCII 수식 KaTeX 정제
--   [12]  7차 정제(v2.5): S3 보기/기호/어순 복원 · KMMLU/MMMLU 수식 보정 · ORCA_KR 오역 교정 · 개념 오매핑 153건 재매핑 · 불량 29건 삭제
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

-- ============================================================================
-- [12] 7차 정제(v2.5): S3 보기/기호/어순 복원 · KMMLU/MMMLU 수식 정밀 보정
--                     · ORCA_KR 오역/중복단위 교정 · 개념 오매핑 전수 교정
--                     · 수식 증발/출제오류/복수정답 불량 문항 29건 안전 삭제
-- ============================================================================

-- 12-1) S3 본문 수식 밖 '\%' · 중복 단위 · 오타 · 원문자 함수 · 어순 · 객관식 보기 혼입 복원
UPDATE math_problems
SET question_text = REPLACE(question_text, '몇 \\%', '몇 %')
WHERE problem_code LIKE 'S3_%'
  AND INSTR(question_text, '몇 \\%') > 0;

UPDATE math_problems
SET question_text = REPLACE(question_text, '몸무게(kg) <span class="math-inline "> $(\\mathrm{kg})$</span>', '몸무게(kg)')
WHERE problem_code = 'S3_중등_1_020129'
  AND INSTR(question_text, '$(\\mathrm{kg})$') > 0;

UPDATE math_problems
SET question_text = REPLACE(question_text, '전 체의', '전체의')
WHERE problem_code IN ('S3_중등_1_020139', 'S3_중등_1_020150')
  AND question_text LIKE '%전 체의%';

UPDATE math_problems
SET question_text = REPLACE(question_text, '수학 성적과이 성적을', '수학 성적과 이 성적을')
WHERE problem_code = 'S3_중등_1_020193'
  AND question_text LIKE '%성적과이%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, 'f^{-1}④=2', 'f^{-1}(4)=2'), '(f \\circ f)②=8', '(f \\circ f)(2)=8')
WHERE problem_code = 'S3_고등_1_007127'
  AND question_text LIKE '%④%';

UPDATE math_problems
SET question_text = '$-3 x^{2} y+9 x y^{2}$를 인수분해하면?'
WHERE problem_code = 'S3_중등_3_015480'
  AND question_text LIKE '를 인수분해하면?%';

UPDATE math_problems
SET question_text = '$(x+y)^{2}-36 z^{2}$을 인수분해하면?'
WHERE problem_code = 'S3_중등_3_015510'
  AND question_text LIKE '을 인수분해하면?%';

UPDATE math_problems
SET question_text = '$(a-b)^{2}-36 c^{2}$을 인수분해하면?'
WHERE problem_code = 'S3_중등_3_015514'
  AND question_text LIKE '을 인수분해하면?%';

-- #465: 본문에 혼입된 5지선다 보기를 choices로 분리하고 핵심 개념을 인수분해(9829)로 교정
UPDATE math_problems
SET question_text = '$(x+y)^{2}-64 z^{2}$을 인수분해하면?',
    choices = '① $(x+y-8 z)(x+y+8 z)$ / ② $(x-y-8 z)(x+y+8 z)$ / ③ $(x+y-8 z)(x-y+8 z)$ / ④ $(x+y+8 z)(x-y-8 z)$ / ⑤ $(x+y-8 z)(x+y-8 z)$',
    concept_id = 9829
WHERE problem_code = 'S3_중등_3_015518';

-- S3_중등_1_020158 보기 번호 정렬 및 오타 교정 (4지선다 복원)
UPDATE math_problems
SET question_text = REPLACE(question_text, '<th>등록 방법</th>', '<th>등교 방법</th>'),
    choices = '① $10$명 / ② $15$명 / ③ $16$명 / ④ $30$명',
    answer = '②'
WHERE problem_code = 'S3_중등_1_020158';

-- 12-2) KMMLU 잔여 수식·그리스문자 거듭제곱·대문자 여집합·이항계수·로그 밑·첨자·오타 정밀 교정
UPDATE math_problems
SET question_text = '$A = {}_{8}\\mathrm{C}_{0} + 7 \\cdot {}_{8}\\mathrm{C}_{1} + 7^{2} \\cdot {}_{8}\\mathrm{C}_{2} + \\cdots + 7^{8} \\cdot {}_{8}\\mathrm{C}_{8}$이라고 할 때, $\\log_{4} A$의 값은?'
WHERE problem_code = 'KMMLU_Math_test_86';

UPDATE math_problems
SET question_text = '$\\log_{3}({}_{20}\\mathrm{C}_{0} + 2 \\times {}_{20}\\mathrm{C}_{1} + 2^{2} \\times {}_{20}\\mathrm{C}_{2} + \\cdots + 2^{20} \\times {}_{20}\\mathrm{C}_{20})$의 값은?'
WHERE problem_code = 'KMMLU_Math_train_33';

UPDATE math_problems
SET question_text = '방정식 $x^{3} - 1 = 0$의 한 허근을 $\\omega$라 할 때, $(2 - \\omega^{19})(2 - \\bar{\\omega}^{19})$의 값은? (단, $\\bar{\\omega}$는 $\\omega$의 켤레복소수이다.)'
WHERE problem_code = 'KMMLU_Math_test_137';

UPDATE math_problems
SET question_text = 'x³ - 1 = 0의 한 허근을 ω라 할 때, ω + ω³ + ω⁵ + … + ω²⁰¹⁷ + ω²⁰¹⁹을 간단히 하면?'
WHERE problem_code = 'KMMLU_Math_dev_4';

UPDATE math_problems
SET question_text = 'x³=1의 한 허근을 ω라 할 때, 1+ω+ω²+ω³+ω⁴+…+ω²⁰¹⁴+ω²⁰¹⁵을 간단히 하면?'
WHERE problem_code = 'KMMLU_Math_test_181';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'α2+αβ+β2', 'α²+αβ+β²')
WHERE problem_code = 'KMMLU_Math_test_200';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'α3+β3+5αβ', 'α³+β³+5αβ')
WHERE problem_code = 'KMMLU_Math_test_223';

UPDATE math_problems
SET question_text = REPLACE(question_text, '(5α2-α3-β)(5β2-β3-α)', '(5α²-α³-β)(5β²-β³-α)')
WHERE problem_code = 'KMMLU_Math_test_232';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'α2+β2=1', 'α²+β²=1')
WHERE problem_code = 'KMMLU_Math_test_251';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'SC는', 'Sᶜ는')
WHERE problem_code = 'KMMLU_Math_train_51'
  AND question_text LIKE '%SC는%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, 'BC', 'Bᶜ'), 'AC', 'Aᶜ')
WHERE problem_code = 'KMMLU_Math_test_213'
  AND (question_text LIKE '%BC%' OR question_text LIKE '%AC%');

UPDATE math_problems
SET question_text = REPLACE(question_text, 'AC', 'Aᶜ')
WHERE problem_code = 'KMMLU_Math_test_262'
  AND question_text LIKE '%AC%';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(
        question_text,
        'f1(x)', 'f₁(x)'),
        'f2(x)', 'f₂(x)'),
        'f1(2)', 'f₁(2)'),
        'f2(2)', 'f₂(2)')
WHERE problem_code = 'KMMLU_Math_test_234';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(
        question_text,
        ',Q(x2)', 'Q(x₂),'),
        'x1', 'x₁'),
        'x2', 'x₂'),
        'x3', 'x₃'),
    choices = REPLACE(REPLACE(REPLACE(choices, 'x1', 'x₁'), 'x2', 'x₂'), 'x3', 'x₃')
WHERE problem_code = 'KMMLU_Math_test_236';

UPDATE math_problems
SET question_text = '함수 f(x)=x³+3ax²+(3a²-9)x가 0＜x₁＜x₂인 임의의 두 실수 x₁, x₂에 대하여 (x₁-x₂){f(x₁)-f(x₂)}＞0을 만족시키도록 하는 실수 a의 최솟값은?'
WHERE problem_code = 'KMMLU_Math_test_256';

UPDATE math_problems
SET question_text = '함수 f(x)=-x³+2x²+kx+3 이 임의의 두 실수 x₁, x₂에 대하여 x₁＜x₂이면 f(x₁)＞f(x₂)를 만족한다. 이 때 정수 k의 최댓값은?'
WHERE problem_code = 'KMMLU_Math_test_42';

UPDATE math_problems
SET question_text = '원점을 출발하여 수직선 위를 움직이는 두 점 P, Q의 시각 t에서의 위치 x₁, x₂가 각각 x₁=2t³-6t², x₂=3t²+24t이다. 두 점 사이의 거리의 최댓값은? (단, 0≤t≤5이다.)'
WHERE problem_code = 'KMMLU_Math_test_138';

UPDATE math_problems
SET question_text = '두 함수 f(x)=x+3a, g(x)=bx+c에 대하여 f⁻¹(3)=0, (g∘f⁻¹)(x)=5x-4가 성립할 때, a+b+c의 값은? (단, a, b, c는 상수이다.)'
WHERE problem_code = 'KMMLU_Math_train_62';

UPDATE math_problems
SET question_text = REPLACE(question_text, '곡선  = f(x)위의', '곡선 y = f(x) 위의')
WHERE problem_code = 'KMMLU_Math_test_15';

UPDATE math_problems
SET question_text = REPLACE(question_text, '상수 a, ,b, c', '상수 a, b, c')
WHERE problem_code = 'KMMLU_Math_test_52';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'P(｜Z｜≤1.96 = 0.95', 'P(|Z|≤1.96) = 0.95')
WHERE problem_code = 'KMMLU_Math_test_91';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, '에 에 대하여', '에 대하여'), 'A2-B2', 'A²-B²')
WHERE problem_code = 'KMMLU_Math_test_244';

UPDATE math_problems
SET question_text = '전체집합 U={x | -3≤x≤3, x는 정수}에 대하여 두 조건 p, q가 p: x³+2x²-x-2=0, q: x²+2x-3=0일 때, ‘p이고 ~q’의 진리집합에서 모든 원소의 합은?'
WHERE problem_code = 'KMMLU_Math_test_284';

UPDATE math_problems
SET question_text = REPLACE(question_text, '1212은', '12¹²은')
WHERE problem_code = 'KMMLU_Math_test_197';

UPDATE math_problems
SET question_text = REPLACE(question_text, '61000이', '6¹⁰⁰⁰이')
WHERE problem_code = 'KMMLU_Math_test_243';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, 'log2k', 'log₂k'), 'log4(5k+6)', 'log₄(5k+6)')
WHERE problem_code = 'KMMLU_Math_train_22';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(REPLACE(question_text, 'log5α', 'log₅α'), 'log5β', 'log₅β'), 'logαβ', 'log_α β'), 'logβα', 'log_β α')
WHERE problem_code = 'KMMLU_Math_dev_0';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(REPLACE(question_text, '(log2x)²', '(log₂x)²'), 'log22x²', 'log₂(2x²)'), 'log2k', 'log₂k')
WHERE problem_code = 'KMMLU_Math_test_125';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, '2log2x', '2log₂x'), 'log210x', 'log₂(10x)')
WHERE problem_code = 'KMMLU_Math_test_160';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, 'log4x', 'log₄x'), 'logx2', 'logₓ2')
WHERE problem_code = 'KMMLU_Math_test_219';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, 'log102', 'log₁₀2'), 'log101.02', 'log₁₀1.02')
WHERE problem_code = 'KMMLU_Math_test_257';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, 'log2x', 'log₂x'), '2k+1', '2ᵏ⁺¹')
WHERE problem_code = 'KMMLU_Math_test_268';

UPDATE math_problems
SET question_text = REPLACE(question_text, '16a=27b=xc', '16ᵃ=27ᵇ=xᶜ')
WHERE problem_code = 'KMMLU_Math_test_92';

-- 12-3) MMMLU KaTeX 깨짐(# 미이스케이프, \in, 평문 지수, 환 표기) 정밀 교정
UPDATE math_problems
SET question_text = '모든 실수 $r$과 $s$에 대해 조건 $r \\# 0 = r,\\; r \\# s = s \\# r$, $(r + 1) \\# s = (r \\# s) + s + 1$을 만족하는 수학적 연산 $\\#$을 정의합니다. $11 \\# 5$의 값은 무엇입니까?'
WHERE problem_code = 'MMMLU_high_school_mathematics_4360';

UPDATE math_problems
SET question_text = '$y = x^{2/3}$의 $x = 8$ 주변의 Taylor 다항식에서 $(x - 8)^{2}$ 항의 계수는 무엇입니까?'
WHERE problem_code = 'MMMLU_high_school_mathematics_4323';

UPDATE math_problems
SET question_text = 'R은 환이고 U와 V는 R의 양쪽 아이디얼입니다. 다음 중 반드시 R의 아이디얼이 되어야 하는 것은 무엇입니까?\nI. $\\{u + v : u \\in U \\text{ 및 } v \\in V\\}$\nII. $\\{uv : u \\in U \\text{ 및 } v \\in V\\}$\nIII. $\\{x : x \\in U \\text{ 및 } x \\in V\\}$'
WHERE problem_code = 'MMMLU_college_mathematics_1163';

UPDATE math_problems
SET question_text = '환 $\\mathbb{Z}_{3} \\times 3\\mathbb{Z}$의 표수를 구하십시오.'
WHERE problem_code = 'MMMLU_abstract_algebra_41';

UPDATE math_problems
SET question_text = '환 $\\mathbb{Z}_{3} \\times \\mathbb{Z}_{3}$의 표수를 구하십시오.'
WHERE problem_code = 'MMMLU_abstract_algebra_73';

UPDATE math_problems
SET question_text = '환 $\\mathbb{Z} \\times \\mathbb{Z}$의 표수를 구하십시오.'
WHERE problem_code = 'MMMLU_abstract_algebra_77';

UPDATE math_problems
SET question_text = '$\\mathbb{Z}_{3}$에서 $\\mathbb{Z}_{3}[x]/(x^{3} + x^{2} + c)$이 체가 되는 모든 $c$를 구하십시오.'
WHERE problem_code = 'MMMLU_abstract_algebra_47';

UPDATE math_problems
SET question_text = '$\\mathbb{Z}_{3}$에서 $\\mathbb{Z}_{3}[x]/(x^{3} + cx^{2} + 1)$이 체가 되는 모든 $c$를 구하십시오.'
WHERE problem_code = 'MMMLU_abstract_algebra_51';

-- 12-4) ORCA_KR 중복 단위·오역·오타 일괄 및 개별 교정
UPDATE math_problems
SET question_text = REPLACE(question_text, 'cm(cm)', 'cm')
WHERE problem_code LIKE 'ORCA_KR_%'
  AND INSTR(question_text, 'cm(cm)') > 0;

UPDATE math_problems
SET question_text = REPLACE(question_text, '입방 센티미터(cm)', '세제곱센티미터(cm³)')
WHERE problem_code = 'ORCA_KR_13';

UPDATE math_problems
SET question_text = REPLACE(question_text, '정육면체 상자의 길이는 18센티미터(cm), 너비는 10센티미터(cm), 높이는 2센티미터(cm)', '직육면체 상자의 길이는 18센티미터(cm), 너비는 10센티미터(cm), 높이는 2센티미터(cm)')
WHERE problem_code = 'ORCA_KR_61';

UPDATE math_problems
SET question_text = '정다각형의 둘레는 49센티미터(cm)이고 한 변의 길이는 7센티미터(cm)입니다. 이 도형의 변은 총 몇 개인가요?'
WHERE problem_code = 'ORCA_KR_150';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'A79와 21B는', 'A78과 21B는')
WHERE problem_code = 'ORCA_KR_168';

UPDATE math_problems
SET question_text = '밑면의 넓이가 10제곱센티미터(cm²)이고 높이가 73센티미터(cm)인 직육면체보다 부피가 1세제곱센티미터(cm³) 작은 정육면체의 한 모서리의 길이가 몇 센티미터(cm)인지 구합니다.'
WHERE problem_code = 'ORCA_KR_232';

UPDATE math_problems
SET question_text = REPLACE(question_text, '큐브 모양의 상자', '직육면체 모양의 상자')
WHERE problem_code = 'ORCA_KR_270';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'A에 몇 번을 넣어야', 'A에 어떤 숫자를 넣어야')
WHERE problem_code = 'ORCA_KR_315';

UPDATE math_problems
SET question_text = '빗변의 길이가 5이고 다른 한 변의 길이가 3인 직각삼각형의 나머지 한 변의 길이는 얼마입니까?'
WHERE problem_code = 'ORCA_KR_406';

UPDATE math_problems
SET question_text = '가로가 세로보다 2cm 더 긴 직사각형의 둘레가 16cm인 경우, 가로의 길이는 얼마입니까?'
WHERE problem_code = 'ORCA_KR_411';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, '큐보드를', '직육면체를'), '큐보이드의', '직육면체의')
WHERE problem_code = 'ORCA_KR_421';

UPDATE math_problems
SET question_text = REPLACE(question_text, '사변형 피라미드', '정사각뿔')
WHERE problem_code = 'ORCA_KR_465';

UPDATE math_problems
SET question_text = REPLACE(question_text, '큐보이드 공간', '직육면체 공간')
WHERE problem_code = 'ORCA_KR_504';

UPDATE math_problems
SET question_text = REPLACE(question_text, '게이영은', '가영은')
WHERE problem_code = 'ORCA_KR_535';

UPDATE math_problems
SET question_text = '진형은 큰 딱지 12개와 작은 딱지 34개를 가지고 있었습니다. 진형은 딱지치기 게임을 하면서 큰 딱지 몇 개를 잃었고, 작은 딱지는 잃은 큰 딱지의 3배만큼 잃었습니다. 진형이 현재 가지고 있는 딱지의 수가 30개라면, 진형은 몇 개의 큰 딱지를 잃었을까요?'
WHERE problem_code = 'ORCA_KR_543';

UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, '프리즘', '각기둥'), '피라미드', '각뿔')
WHERE problem_code = 'ORCA_KR_568';

UPDATE math_problems
SET question_text = REPLACE(question_text, '삼각 프리즘', '삼각기둥')
WHERE problem_code = 'ORCA_KR_574';

UPDATE math_problems
SET question_text = '네 변의 길이가 모두 같은 마름모가 있습니다. 두 대각선의 길이가 9센티미터(cm)와 14센티미터(cm)인 경우, 그 넓이는 얼마입니까?'
WHERE problem_code = 'ORCA_KR_607';

UPDATE math_problems
SET question_text = '한 변의 길이가 20센티미터(cm)인 정사각형 모양의 액자가 있습니다. 이 액자에 넣을 수 있는 가장 큰 원형 메달의 넓이는 얼마입니까? (단, 원주율은 3.14로 계산합니다.)'
WHERE problem_code = 'ORCA_KR_637';

UPDATE math_problems
SET question_text = '직각을 낀 두 변의 길이가 각각 5와 12인 직각삼각형의 빗변의 길이는 얼마입니까?'
WHERE problem_code = 'ORCA_KR_694';

UPDATE math_problems
SET question_text = REPLACE(question_text, '정렬된 쌍', '순서쌍')
WHERE problem_code = 'ORCA_KR_742';

UPDATE math_problems
SET question_text = '밑면의 넓이가 10제곱센티미터(cm²)이고 높이가 73센티미터(cm)인 직육면체 모양의 상자보다 부피가 1세제곱센티미터(cm³) 작은 정육면체 모양의 상자의 한 모서리의 길이(cm)는 얼마입니까?'
WHERE problem_code = 'ORCA_KR_776';

UPDATE math_problems
SET question_text = REPLACE(question_text, '정육면체 모양의', '직육면체 모양의')
WHERE problem_code = 'ORCA_KR_808';

UPDATE math_problems
SET question_text = REPLACE(question_text, 'Eunji가', '은지가')
WHERE problem_code = 'ORCA_KR_837';

UPDATE math_problems
SET question_text = '정육면체 모양의 캐비닛의 부피가 밑면 가로 70cm, 세로 40cm, 높이 150cm인 직육면체 모양의 캐비닛의 부피보다 204,000cm³ 작을 때, 정육면체 캐비닛의 한 모서리의 길이는 몇 센티미터(cm)입니까?'
WHERE problem_code = 'ORCA_KR_916';

UPDATE math_problems
SET question_text = REPLACE(question_text, '문자열', '끈')
WHERE problem_code = 'ORCA_KR_980';

-- 12-5) 핵심 개념(concept_id) 오매핑 전수 교정 (math_concepts 실존 PK 기준)
-- (a) ORCA_KR: 각기둥의 부피(9079) · 각기둥의 겉넓이(9077) · 다면체(9067) · 각뿔(9069)
UPDATE math_problems SET concept_id = 9079
WHERE problem_code IN (
    'ORCA_KR_13', 'ORCA_KR_232', 'ORCA_KR_270', 'ORCA_KR_421', 'ORCA_KR_430',
    'ORCA_KR_504', 'ORCA_KR_574', 'ORCA_KR_599', 'ORCA_KR_606', 'ORCA_KR_776',
    'ORCA_KR_799', 'ORCA_KR_808', 'ORCA_KR_916'
);

UPDATE math_problems SET concept_id = 9077
WHERE problem_code IN ('ORCA_KR_61', 'ORCA_KR_225', 'ORCA_KR_410', 'ORCA_KR_535');

UPDATE math_problems SET concept_id = 9067 WHERE problem_code = 'ORCA_KR_568';
UPDATE math_problems SET concept_id = 9069 WHERE problem_code = 'ORCA_KR_465';

-- (b) ORCA_KR: 피타고라스 정리(8404) · 원의 둘레와 넓이(9064) · 사다리꼴의 넓이(398) · 다각형/넓이(10330, 5266)
UPDATE math_problems SET concept_id = 8404
WHERE problem_code IN ('ORCA_KR_255', 'ORCA_KR_264', 'ORCA_KR_406', 'ORCA_KR_694', 'ORCA_KR_729');

UPDATE math_problems SET concept_id = 9064
WHERE problem_code IN ('ORCA_KR_637', 'ORCA_KR_961');

UPDATE math_problems SET concept_id = 398
WHERE problem_code IN ('ORCA_KR_12', 'ORCA_KR_812', 'ORCA_KR_883');

UPDATE math_problems SET concept_id = 10330
WHERE problem_code IN ('ORCA_KR_34', 'ORCA_KR_448', 'ORCA_KR_564', 'ORCA_KR_638', 'ORCA_KR_724', 'ORCA_KR_791', 'ORCA_KR_842');

UPDATE math_problems SET concept_id = 5266 WHERE problem_code = 'ORCA_KR_150';
UPDATE math_problems SET concept_id = 7123 WHERE problem_code = 'ORCA_KR_607';

-- (c) ORCA_KR: 평균(9924) · 경우의 수(8420) · 비례식(10752) · 일(9170) · 거속시(9171) · 나이(2849) · 자릿수(9167)
UPDATE math_problems SET concept_id = 9924
WHERE problem_code IN ('ORCA_KR_112', 'ORCA_KR_269', 'ORCA_KR_330', 'ORCA_KR_872', 'ORCA_KR_998');

UPDATE math_problems SET concept_id = 8420
WHERE problem_code IN ('ORCA_KR_304', 'ORCA_KR_740', 'ORCA_KR_742');

UPDATE math_problems SET concept_id = 10752
WHERE problem_code IN ('ORCA_KR_102', 'ORCA_KR_459', 'ORCA_KR_512', 'ORCA_KR_851');

UPDATE math_problems SET concept_id = 9170
WHERE problem_code IN ('ORCA_KR_181', 'ORCA_KR_476', 'ORCA_KR_674');

UPDATE math_problems SET concept_id = 9171
WHERE problem_code IN ('ORCA_KR_573', 'ORCA_KR_707');

UPDATE math_problems SET concept_id = 2849 WHERE problem_code = 'ORCA_KR_21';

UPDATE math_problems SET concept_id = 9167
WHERE problem_code IN ('ORCA_KR_42', 'ORCA_KR_396', 'ORCA_KR_609', 'ORCA_KR_810');

-- (d) ORCA_KR: 일차방정식의 활용-수에 대한 문제(1264) & 일반 활용(1263) & 연립활용(4803)
UPDATE math_problems SET concept_id = 1264
WHERE problem_code IN (
    'ORCA_KR_32', 'ORCA_KR_46', 'ORCA_KR_124', 'ORCA_KR_127', 'ORCA_KR_151',
    'ORCA_KR_155', 'ORCA_KR_167', 'ORCA_KR_186', 'ORCA_KR_198', 'ORCA_KR_201',
    'ORCA_KR_351', 'ORCA_KR_367', 'ORCA_KR_451', 'ORCA_KR_552', 'ORCA_KR_646',
    'ORCA_KR_678', 'ORCA_KR_690', 'ORCA_KR_698', 'ORCA_KR_709', 'ORCA_KR_773',
    'ORCA_KR_837', 'ORCA_KR_864', 'ORCA_KR_874', 'ORCA_KR_888', 'ORCA_KR_920',
    'ORCA_KR_929', 'ORCA_KR_954', 'ORCA_KR_972', 'ORCA_KR_986'
);

UPDATE math_problems SET concept_id = 1263
WHERE problem_code IN (
    'ORCA_KR_100', 'ORCA_KR_111', 'ORCA_KR_131', 'ORCA_KR_160', 'ORCA_KR_180',
    'ORCA_KR_251', 'ORCA_KR_253', 'ORCA_KR_272', 'ORCA_KR_307', 'ORCA_KR_340',
    'ORCA_KR_349', 'ORCA_KR_360', 'ORCA_KR_407', 'ORCA_KR_489', 'ORCA_KR_494',
    'ORCA_KR_499', 'ORCA_KR_503', 'ORCA_KR_517', 'ORCA_KR_518', 'ORCA_KR_543',
    'ORCA_KR_562', 'ORCA_KR_602', 'ORCA_KR_652', 'ORCA_KR_697', 'ORCA_KR_716',
    'ORCA_KR_722', 'ORCA_KR_782', 'ORCA_KR_786', 'ORCA_KR_805', 'ORCA_KR_823',
    'ORCA_KR_825', 'ORCA_KR_826', 'ORCA_KR_833', 'ORCA_KR_840', 'ORCA_KR_844',
    'ORCA_KR_850', 'ORCA_KR_855', 'ORCA_KR_886', 'ORCA_KR_895', 'ORCA_KR_938',
    'ORCA_KR_980'
);

-- (e) KMMLU 핵심 오매핑 교정
UPDATE math_problems SET concept_id = 5534 WHERE problem_code IN ('KMMLU_Math_train_33', 'KMMLU_Math_test_86');  -- 이항정리
UPDATE math_problems SET concept_id = 5776 WHERE problem_code = 'KMMLU_Math_test_213';                           -- 조건부확률
UPDATE math_problems SET concept_id = 114  WHERE problem_code = 'KMMLU_Math_test_262';                           -- 여집합과 차집합의 성질
UPDATE math_problems SET concept_id = 4706 WHERE problem_code = 'KMMLU_Math_test_236';                           -- 수직선 위의 선분의 내분점
UPDATE math_problems SET concept_id = 4722 WHERE problem_code = 'KMMLU_Math_test_226';                           -- 좌표평면 위의 선분의 내분점과 외분점
UPDATE math_problems SET concept_id = 3188 WHERE problem_code = 'KMMLU_Math_test_253';                           -- 두 직선이 이루는 각 (공간도형)
UPDATE math_problems SET concept_id = 9219 WHERE problem_code IN ('KMMLU_Math_test_42', 'KMMLU_Math_test_256');  -- 함수의 증가와 감소의 판정
UPDATE math_problems SET concept_id = 5510 WHERE problem_code = 'KMMLU_Math_test_6';                             -- 중복조합
UPDATE math_problems SET concept_id = 5533 WHERE problem_code = 'KMMLU_Math_test_13';                            -- 순열/조합 비교
UPDATE math_problems SET concept_id = 5770 WHERE problem_code = 'KMMLU_Math_test_66';                            -- 수학적 확률
UPDATE math_problems SET concept_id = 2831 WHERE problem_code IN ('KMMLU_Math_train_9', 'KMMLU_Math_train_60', 'KMMLU_Math_test_115'); -- 항등식과 방정식

-- (f) MMMLU 고등심화·대학수학 오매핑 교정
UPDATE math_problems SET concept_id = 5533 WHERE problem_code = 'MMMLU_high_school_mathematics_4309';            -- MISSISSIPPI 회문 -> 순열/조합
UPDATE math_problems SET concept_id = 4260 WHERE problem_code = 'MMMLU_high_school_mathematics_4323';            -- Taylor 다항식 -> 이계도함수
UPDATE math_problems SET concept_id = 190  WHERE problem_code = 'MMMLU_high_school_mathematics_4360';            -- 이항연산 # -> 함수
UPDATE math_problems SET concept_id = 3883 WHERE problem_code IN (                                               -- 환·아이디얼·표수 -> 정의
    'MMMLU_college_mathematics_1163',
    'MMMLU_abstract_algebra_41',
    'MMMLU_abstract_algebra_73',
    'MMMLU_abstract_algebra_77'
);

-- 12-6) 수식 증발 · 출제 오류 · 복수정답 · VLM 이미지 설명 잔여 불량 문항 29건 FK 보호 안전 삭제
DELETE FROM math_problems
WHERE problem_code IN (
    'S3_중등_2_019068',           -- VLM 이미지 캡션 잔여
    'S3_중등_1_020076',           -- 복수정답(정답 2개) + 보기 ② 누락 파손
    'KMMLU_Math_train_28',       -- F(x) 정의식 누락
    'KMMLU_Math_train_37',       -- f(x), g(x) 조건식 누락
    'KMMLU_Math_train_55',       -- 복소수 등식 누락
    'KMMLU_Math_train_63',       -- F(x) 적분식 누락
    'KMMLU_Math_train_77',       -- 회전체 곡선식 누락
    'KMMLU_Math_test_32',        -- 확률 조건식 누락
    'KMMLU_Math_test_59',        -- F(x) 함수식 누락
    'KMMLU_Math_test_69',        -- 연립방정식 누락
    'KMMLU_Math_test_73',        -- 아래 조건 목록 누락
    'KMMLU_Math_test_90',        -- 출제 오류(전항 정답 처리) 문항
    'KMMLU_Math_test_103',       -- 함수 관계식 누락
    'KMMLU_Math_test_104',       -- 두 점 위치함수 누락
    'KMMLU_Math_test_119',       -- 연립방정식 누락
    'KMMLU_Math_test_123',       -- 복소수 등식 누락
    'KMMLU_Math_test_130',       -- 확률 좌변 누락(=1/3)
    'KMMLU_Math_test_143',       -- 삼각형 변 길이 조건 누락
    'KMMLU_Math_test_164',       -- 함수 조건식 누락
    'KMMLU_Math_test_166',       -- 다항함수 조건식 누락
    'KMMLU_Math_test_169',       -- 점 P 자취 조건 누락
    'KMMLU_Math_test_179',       -- 이차함수 조건식 누락
    'KMMLU_Math_test_186',       -- 복소수 등식 누락
    'KMMLU_Math_test_207',       -- 확률변수 조건 누락
    'KMMLU_Math_test_215',       -- 접선 대상 곡선식 누락
    'KMMLU_Math_test_240',       -- 합성함수 부등식 누락
    'KMMLU_Math_test_267',       -- 정수 조건 분수식 누락
    'KMMLU_Math_test_273',       -- 함수 대칭/주기식 누락
    'MMMLU_abstract_algebra_34'  -- dim(W) < 1 원문 손상 명제
)
  AND NOT EXISTS (SELECT 1 FROM study_log_detail d WHERE d.problem_id = math_problems.problem_id)
  AND NOT EXISTS (SELECT 1 FROM ai_coaching_log a WHERE a.problem_id = math_problems.problem_id)
  AND NOT EXISTS (SELECT 1 FROM board b WHERE b.problem_id = math_problems.problem_id);

SET SQL_SAFE_UPDATES = 1;

-- ============================================================================
-- [실행 후 검증] 최종 문항 수 · 학교급/영역 분포 · 주요 교정 샘플 · v2.5 0건 회귀 검증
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

-- [v2.5 0건 회귀 검증] 기대 결과: 0 rows returned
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
  AND question_text NOT REGEXP '<(table|tbody|thead|tr|td|th|div|span|br|p|sub|sup|b|i|strong|em|img|ul|ol|li)[ >]'
UNION ALL
SELECT problem_code, 's3_escaped_pct_outside_math' AS issue
FROM math_problems
WHERE problem_code LIKE 'S3_%'
  AND INSTR(question_text, '몇 \\%') > 0
UNION ALL
SELECT problem_code, 'unescaped_hash_in_math' AS issue
FROM math_problems
WHERE question_text REGEXP '\\$[^$]*(?<!\\\\)#[^$]*\\$'
UNION ALL
SELECT problem_code, 'dup_cm_unit' AS issue
FROM math_problems
WHERE INSTR(question_text, 'cm(cm)') > 0
UNION ALL
SELECT problem_code, 'circled_func_bug' AS issue
FROM math_problems
WHERE question_text REGEXP '[a-zA-Z})][①②③④⑤]|[①②③④⑤][[:space:]]*='
UNION ALL
SELECT problem_code, 'mc_incomplete_choices' AS issue
FROM math_problems
WHERE problem_type = '객관식'
  AND (choices IS NULL OR INSTR(choices, '②') = 0)
UNION ALL
SELECT problem_code, 'kmmlu_missing_cond' AS issue
FROM math_problems
WHERE problem_code LIKE 'KMMLU_%'
  AND (question_text LIKE '%가 를 %' OR question_text LIKE '%단,  는 %' OR question_text LIKE '%÷?%');
 