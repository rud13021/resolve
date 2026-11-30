import os
import pandas as pd
import pymysql
import getpass

# ============================================================================
# 1. DB 접속 정보 설정 (로컬 환경에 맞게 수정)
# ============================================================================
DB_CONFIG = {
    "host": "localhost",
    "port": 3306,
    "user": "root",
    "password": getpass.getpass("MySQL root 비밀번호 입력: "),
    "database": "resolve_db",
    "charset": "utf8mb4",
    "autocommit": False,
}

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
CSV_DIR = os.path.join(BASE_DIR, "output_csv")


def to_none(val):
    """pandas NaN/빈 값을 MySQL NULL(None)로 안전하게 변환"""
    if pd.isna(val):
        return None
    s = str(val).strip()
    return s if s != "" else None


def load_all():
    conn = pymysql.connect(**DB_CONFIG)
    try:
        with conn.cursor() as cur:
            # ----------------------------------------------------------------
            # Step 1. math_concepts 적재 (1,631건)
            # ----------------------------------------------------------------
            df_concepts = pd.read_csv(
                os.path.join(CSV_DIR, "math_concepts.csv"), encoding="utf-8-sig"
            )
            concept_rows = [
                (
                    int(r["concept_id"]),
                    str(r["name"]).strip(),
                    str(r["semester"]).strip(),
                    to_none(r["description"]),
                    to_none(r["chapter"]),
                )
                for _, r in df_concepts.iterrows()
            ]
            sql_concepts = """
                INSERT INTO math_concepts (concept_id, name, semester, description, chapter)
                VALUES (%s, %s, %s, %s, %s)
                ON DUPLICATE KEY UPDATE
                    name = VALUES(name),
                    semester = VALUES(semester),
                    description = VALUES(description),
                    chapter = VALUES(chapter)
            """
            cur.executemany(sql_concepts, concept_rows)
            print(f"[1/3] math_concepts 적재 완료: {len(concept_rows)}건")

            # ----------------------------------------------------------------
            # Step 2. math_concept_edges 적재 (3,446건)
            # ----------------------------------------------------------------
            df_edges = pd.read_csv(
                os.path.join(CSV_DIR, "math_concept_edges.csv"), encoding="utf-8-sig"
            )
            edge_rows = [
                (int(r["from_concept_id"]), int(r["to_concept_id"]))
                for _, r in df_edges.iterrows()
            ]
            sql_edges = """
                INSERT IGNORE INTO math_concept_edges (from_concept_id, to_concept_id)
                VALUES (%s, %s)
            """
            cur.executemany(sql_edges, edge_rows)
            print(f"[2/3] math_concept_edges 적재 완료: {len(edge_rows)}건")

            # ----------------------------------------------------------------
            # Step 3. math_problems 적재 (2,010건)
            # ----------------------------------------------------------------
            df_problems = pd.read_csv(
                os.path.join(CSV_DIR, "math_problems_clean_final.csv"), encoding="utf-8-sig"
            )
            # 미세 표기 통일: '대학수학(선형대수/미적분)'(2건) -> '대학수학(미적분/선형대수)'
            df_problems["category"] = df_problems["category"].replace(
                {"대학수학(선형대수/미적분)": "대학수학(미적분/선형대수)"}
            )

            problem_rows = [
                (
                    str(r["problem_code"]).strip(),
                    str(r["school"]).strip(),
                    str(r["grade"]).strip(),
                    str(r["semester"]).strip(),
                    str(r["category"]).strip(),
                    str(r["problem_type"]).strip(),
                    str(r["difficulty"]).strip(),
                    str(r["achievement_standard"]).strip(),
                    str(r["question_text"]),
                    to_none(r["choices"]),
                    str(r["answer"]).strip(),
                    to_none(r["solution"]),
                    int(r["concept_id"]),
                )
                for _, r in df_problems.iterrows()
            ]
            sql_problems = """
                INSERT INTO math_problems (
                    problem_code, school, grade, semester, category,
                    problem_type, difficulty, achievement_standard,
                    question_text, choices, answer, solution, concept_id
                )
                VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s)
                ON DUPLICATE KEY UPDATE
                    category = VALUES(category),
                    question_text = VALUES(question_text),
                    choices = VALUES(choices),
                    answer = VALUES(answer),
                    solution = VALUES(solution),
                    concept_id = VALUES(concept_id)
            """
            # 500건씩 청크(Chunk) 적재 (max_allowed_packet 초과 방지)
            chunk_size = 500
            for i in range(0, len(problem_rows), chunk_size):
                cur.executemany(sql_problems, problem_rows[i : i + chunk_size])
            print(f"[3/3] math_problems 적재 완료: {len(problem_rows)}건")

            conn.commit()

            # ----------------------------------------------------------------
            # Step 4. 적재 결과 검증
            # ----------------------------------------------------------------
            print("\n=== DB 적재 검증 ===")
            for tbl in ("math_concepts", "math_concept_edges", "math_problems"):
                cur.execute(f"SELECT COUNT(*) FROM {tbl}")
                print(f" - {tbl}: {cur.fetchone()[0]:,}건")

    except Exception as e:
        conn.rollback()
        print(f"[ERROR] 적재 실패로 롤백되었습니다: {e}")
        raise
    finally:
        conn.close()


if __name__ == "__main__":
    load_all()