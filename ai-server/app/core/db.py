import pymysql
from pymysql.cursors import DictCursor
from app.core.config import settings


def get_connection():
    return pymysql.connect(
        host=settings.DB_HOST,
        port=settings.DB_PORT,
        user=settings.DB_USER,
        password=settings.DB_PASSWORD,
        database=settings.DB_NAME,
        charset="utf8mb4",
        cursorclass=DictCursor,
    )


def fetch_problem_and_prereqs(problem_id: int, max_depth: int = 3):
    """문제 상세 정보 + WITH RECURSIVE 선수 개념 트리 조회"""
    conn = get_connection()
    try:
        with conn.cursor() as cur:
            cur.execute(
                """
                SELECT p.*, c.name AS concept_name, c.semester AS concept_semester,
                       c.description AS concept_description, c.chapter AS concept_chapter
                FROM math_problems p
                JOIN math_concepts c ON p.concept_id = c.concept_id
                WHERE p.problem_id = %s
                """,
                (problem_id,),
            )
            problem = cur.fetchone()
            if not problem:
                return None, []

            cur.execute(
                """
                WITH RECURSIVE prereq_tree AS (
                    SELECT c.concept_id, c.name, c.semester, c.description, 0 AS depth
                    FROM math_concepts c
                    WHERE c.concept_id = %s
                    UNION ALL
                    SELECT c.concept_id, c.name, c.semester, c.description, pt.depth + 1 AS depth
                    FROM prereq_tree pt
                    JOIN math_concept_edges e ON pt.concept_id = e.from_concept_id
                    JOIN math_concepts c ON e.to_concept_id = c.concept_id
                    WHERE pt.depth < %s
                )
                SELECT concept_id, name, semester, description, MIN(depth) AS depth
                FROM prereq_tree
                GROUP BY concept_id, name, semester, description
                ORDER BY depth ASC, concept_id ASC
                """,
                (problem["concept_id"], max_depth),
            )
            prereqs = cur.fetchall()
            return problem, prereqs
    finally:
        conn.close()


def fetch_weekly_study_summary(member_id: int, days: int = 7):
    """최근 N일간(오늘 포함, 시작일 00:00 기준) 회원의 영역별 정답률, 오답 빈출 개념, 뿌리 선수 개념 집계"""
    days_offset = max(days - 1, 0)
    conn = get_connection()
    try:
        with conn.cursor() as cur:
            # 1) 회원 기본 정보
            cur.execute(
                "SELECT member_id, name, nickname, school_level, grade, target_level, daily_goal_count "
                "FROM member WHERE member_id = %s",
                (member_id,),
            )
            member = cur.fetchone()
            if not member:
                return None

            # 2) 최근 N일 영역별 풀이 통계 (시작일 00:00 부터)
            cur.execute(
                """
                SELECT p.category,
                       COUNT(*) AS total_count,
                       SUM(CASE WHEN d.is_correct = 1 THEN 1 ELSE 0 END) AS correct_count,
                       SUM(CASE WHEN d.is_correct = 0 THEN 1 ELSE 0 END) AS wrong_count
                FROM study_log_detail d
                JOIN math_problems p ON d.problem_id = p.problem_id
                WHERE d.member_id = %s
                  AND d.solved_at >= CURDATE() - INTERVAL %s DAY
                GROUP BY p.category
                ORDER BY (SUM(CASE WHEN d.is_correct = 1 THEN 1 ELSE 0 END) / COUNT(*)) ASC, wrong_count DESC
                """,
                (member_id, days_offset),
            )
            raw_cats = cur.fetchall()
            category_stats = []
            for r in raw_cats:
                total = int(r["total_count"])
                correct = int(r["correct_count"])
                wrong = int(r["wrong_count"])
                category_stats.append({
                    "category": r["category"],
                    "total_count": total,
                    "correct_count": correct,
                    "wrong_count": wrong,
                    "accuracy": round((correct / total) * 100, 1) if total > 0 else 0.0,
                })

            # 3) 반복 오답 개념 TOP 5 + 오답 원인 태그 (시작일 00:00 부터)
            cur.execute(
                """
                SELECT c.concept_id, c.name AS concept_name, c.semester,
                       COUNT(*) AS wrong_count,
                       GROUP_CONCAT(DISTINCT d.wrong_reason SEPARATOR ', ') AS wrong_reasons
                FROM study_log_detail d
                JOIN math_problems p ON d.problem_id = p.problem_id
                JOIN math_concepts c ON p.concept_id = c.concept_id
                WHERE d.member_id = %s
                  AND d.is_correct = 0
                  AND d.solved_at >= CURDATE() - INTERVAL %s DAY
                GROUP BY c.concept_id, c.name, c.semester
                ORDER BY wrong_count DESC
                LIMIT 5
                """,
                (member_id, days_offset),
            )
            weak_concepts = [
                {
                    "concept_id": int(r["concept_id"]),
                    "concept_name": r["concept_name"],
                    "semester": r["semester"],
                    "wrong_count": int(r["wrong_count"]),
                    "wrong_reasons": r["wrong_reasons"],
                }
                for r in cur.fetchall()
            ]

            # 4) 최빈 오답 개념의 핵심 선수 개념(depth=1) 1개 추적 (뿌리 개념)
            root_concept = None
            if weak_concepts:
                top_cid = weak_concepts[0]["concept_id"]
                cur.execute(
                    """
                    SELECT c.concept_id, c.name, c.semester, c.description
                    FROM math_concept_edges e
                    JOIN math_concepts c ON e.to_concept_id = c.concept_id
                    WHERE e.from_concept_id = %s
                    LIMIT 1
                    """,
                    (top_cid,),
                )
                root_concept = cur.fetchone()
                if not root_concept:
                    root_concept = {
                        "concept_id": top_cid,
                        "name": weak_concepts[0]["concept_name"],
                        "semester": weak_concepts[0]["semester"],
                        "description": None,
                    }

            return {
                "member": member,
                "category_stats": category_stats,
                "weak_concepts": weak_concepts,
                "root_concept": root_concept,
            }
    finally:
        conn.close()