USE resolve_db;

-- [0] 사전 점검 (수정 전 잔여 건수 확인)
SELECT concept_id, name
FROM math_concepts
WHERE description LIKE '%m(me0)%'
   OR description LIKE '%\\mleft%'
   OR description LIKE '%\\mright%'
   OR description LIKE '%\\exponentialE%'
   OR description LIKE '%\\differencedelta%'
   OR description LIKE '%\\sqrt[]%'
   OR description REGEXP '\\$[^$]*[\\r\\n]+[^$]*\\$';

SELECT problem_id, problem_code
FROM math_problems
WHERE achievement_standard LIKE '%root(%';

SELECT problem_id, problem_code, achievement_standard
FROM math_problems
WHERE problem_id BETWEEN 613 AND 636
  AND (
    achievement_standard LIKE '%root(%'
    OR question_text LIKE '%mleft%'
    OR question_text LIKE '%mright%'
    OR question_text LIKE '%\\sqrt[]%'
    OR COALESCE(choices, '') LIKE '%root(%'
    OR COALESCE(solution, '') LIKE '%mleft%'
  );

-- [1] 매크로/기호 정규화
UPDATE math_concepts
SET description = REPLACE(description, 'm(me0)', 'm \\neq 0')
WHERE description LIKE '%m(me0)%';

UPDATE math_concepts
SET description = REPLACE(REPLACE(description, '\\mleft', '\\left'), '\\mright', '\\right')
WHERE description LIKE '%\\mleft%' OR description LIKE '%\\mright%';

UPDATE math_concepts
SET description = REPLACE(description, '\\exponentialE', 'e')
WHERE description LIKE '%\\exponentialE%';

UPDATE math_concepts
SET description = REPLACE(description, '\\differencedelta', '\\Delta ')
WHERE description LIKE '%\\differencedelta%';

UPDATE math_concepts
SET description = REPLACE(description, '\\sqrt[]', '\\sqrt')
WHERE description LIKE '%\\sqrt[]%';

-- [2] 확인된 개별 개념 설명 보정 (필요 시 본문 원문 재확인 후 적용)
UPDATE math_concepts
SET description = '분모의 유리화는 $a > 0, b > 0$일 때, $\\frac{a}{\\sqrt{b}} = \\frac{a\\sqrt{b}}{b}$이고, $\\frac{c}{\\sqrt{a}+\\sqrt{b}} = \\frac{c(\\sqrt{a}-\\sqrt{b})}{a-b}$ ($a \\neq b$)로 변형하여 분모를 유리수로 만드는 과정이다.'
WHERE name = '분모의 유리화'
  AND description LIKE '%\\sqrt[]%';

UPDATE math_concepts
SET description = REGEXP_REPLACE(description, '\\$A[[:space:]]*e[[:space:]]*B\\$', '$A \\neq B$')
WHERE name = '서로 같은 집합';

UPDATE math_concepts
SET description = REGEXP_REPLACE(description, '\\$f[[:space:]]*e[[:space:]]*g\\$', '$f \\neq g$')
WHERE name = '서로 같은 함수';

-- [3] 문제 성취기준 내 root(...) 평문 정리
UPDATE math_problems
SET achievement_standard = REGEXP_REPLACE(achievement_standard, 'root\\(([^)]+)\\)', '√($1)')
WHERE achievement_standard LIKE '%root(%';

-- [4] 사후 검증 (0건에 가까워졌는지 확인)
SELECT concept_id, name
FROM math_concepts
WHERE description LIKE '%m(me0)%'
   OR description LIKE '%\\mleft%'
   OR description LIKE '%\\mright%'
   OR description LIKE '%\\exponentialE%'
   OR description LIKE '%\\differencedelta%'
   OR description LIKE '%\\sqrt[]%';