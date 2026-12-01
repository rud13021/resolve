import os
import re
import numpy as np
import pandas as pd
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
CSV_DIR = os.path.join(BASE_DIR, "output_csv")

CONCEPTS_PATH = os.path.join(CSV_DIR, "math_concepts.csv")
PROBLEMS_PATH = os.path.join(CSV_DIR, "math_problems_clean_final.csv")


def fix_category(row):
    p_code = str(row["problem_code"])
    ach = str(row["achievement_standard"])
    cat = str(row["category"])

    if p_code.startswith("S3_"):
        if "[9수01-" in ach:
            return "수와 연산"
        elif any(k in ach for k in ["[9수02-14]", "[9수02-16]", "[9수02-18]", "[10공수2-03-"]):
            return "함수"
        elif "[9수02-" in ach or "[10공수1-02-" in ach:
            return "문자와 식"
        elif "[9수03-" in ach:
            return "기하"
        elif "[9수04-" in ach or "[10공수1-03-" in ach:
            return "확률과 통계"

    if cat == "대학수학(선형대수/미적분)":
        return "대학수학(미적분/선형대수)"
    return cat


def clean_for_tfidf(text):
    """TF-IDF 매핑 시 노이즈가 되는 HTML 태그, 더미 해설 문구, LaTeX 명령어 제거"""
    if pd.isna(text):
        return ""
    s = str(text)
    if "AI 튜터(RAG)" in s:
        return ""
    s = re.sub(r"<[^>]+>", " ", s)
    s = re.sub(r"\\[a-zA-Z]+", " ", s)
    s = re.sub(r"\s+", " ", s)
    return s.strip()


def run_fix():
    df_c = pd.read_csv(CONCEPTS_PATH, encoding="utf-8-sig")
    df_p = pd.read_csv(PROBLEMS_PATH, encoding="utf-8-sig")
    before_total = len(df_p)

    # ------------------------------------------------------------------
    # [Fix 1] math_concepts.name 내 리터럴 \n 제거 (\ne 등 LaTeX 명령어 보존)
    # ------------------------------------------------------------------
    nl_mask = df_c["name"].str.contains(r"\\n(?![a-zA-Z])", regex=True, na=False)
    nl_fixed = int(nl_mask.sum())
    df_c["name"] = (
        df_c["name"]
        .str.replace(r"\\n(?![a-zA-Z])", " ", regex=True)
        .str.replace(r"\s+", " ", regex=True)
        .str.strip()
    )

    # ------------------------------------------------------------------
    # [Fix 2] 표 숫자 OCR 손상($digit$digit) 및 지문 수식 누락 불량 문항 제거 (34건)
    # ------------------------------------------------------------------
    broken_codes = {
        "S3_중등_1_006239",
        "S3_중등_2_004093",
        "S3_고등_1_020467",
        "S3_고등_1_020498",
    }
    mask_broken = df_p["problem_code"].isin(broken_codes) | df_p["question_text"].str.contains(
        r"\$\d+\$\d+", regex=True, na=False
    )
    removed_cnt = int(mask_broken.sum())
    df_p = df_p[~mask_broken].copy().reset_index(drop=True)

    # ------------------------------------------------------------------
    # [Fix 3] 2022 개정 성취기준 기반 category 오분류 일괄 교정
    # ------------------------------------------------------------------
    old_cats = df_p["category"].copy()
    df_p["category"] = df_p.apply(fix_category, axis=1)
    cat_fixed = int((old_cats != df_p["category"]).sum())

    # ------------------------------------------------------------------
    # [Fix 4] 주관식 choices 오염 제거 & answer 앞 소문제 원문자(①~⑤)/'=' 제거
    # ------------------------------------------------------------------
    sa_mask = df_p["problem_type"] == "주관식"
    sa_choices_fixed = int((sa_mask & df_p["choices"].notna()).sum())
    df_p.loc[sa_mask, "choices"] = np.nan

    old_sa_ans = df_p.loc[sa_mask, "answer"].copy()
    df_p.loc[sa_mask, "answer"] = (
        df_p.loc[sa_mask, "answer"]
        .astype(str)
        .str.replace(r"^[①②③④⑤]\s*", "", regex=True)
        .str.replace(r"^=\s*", "", regex=True)
        .str.strip()
    )
    sa_ans_fixed = int((old_sa_ans != df_p.loc[sa_mask, "answer"]).sum())

    # ------------------------------------------------------------------
    # [Fix 5] HTML·더미 문구 제거 + 학년·영역(단원) 필터링 기반 concept_id 재매핑
    # ------------------------------------------------------------------
    df_valid_c = df_c[~df_c["semester"].str.startswith("초등", na=False)].copy().reset_index(drop=True)
    df_valid_c["top_chapter"] = df_valid_c["chapter"].fillna("").str.split(">").str[0].str.strip()
    df_valid_c["level"] = df_valid_c["semester"].str.split("-").str[0]
    df_valid_c["search_doc"] = (
        (df_valid_c["name"].fillna("") + " ") * 4
        + (df_valid_c["chapter"].fillna("") + " ") * 2
        + df_valid_c["description"].fillna("").apply(clean_for_tfidf)
    )

    df_p["search_doc"] = (
        df_p["achievement_standard"].fillna("") + " "
        + (df_p["question_text"].apply(clean_for_tfidf) + " ") * 2
        + df_p["solution"].apply(clean_for_tfidf)
    )

    vectorizer = TfidfVectorizer(analyzer="char_wb", ngram_range=(2, 4))
    vectorizer.fit(pd.concat([df_valid_c["search_doc"], df_p["search_doc"]]))
    c_vecs = vectorizer.transform(df_valid_c["search_doc"])
    p_vecs = vectorizer.transform(df_p["search_doc"])

    MID_DOMAIN_MAP = {
        "수와 연산": ["수와 연산", "수와연산", "유리수와 소수", "제곱근과 실수"],
        "문자와 식": ["문자와식", "식의 계산", "일차방부등식과 연립일차방정식", "다항식의 곱셈과 인수분해", "이차방정식"],
        "함수": ["좌표평면과 그래프", "함수", "이차함수"],
        "기하": ["기본도형", "평면도형과 입체도형", "도형의 닮음", "도형의 성질", "피타고라스 정리", "삼각비", "원의 성질"],
        "확률과 통계": ["통계", "확률"],
    }

    HIGH_DOMAIN_MAP = {
        "확률과 통계": ["경우의 수", "확률", "통계"],
        "기하": ["공간도형", "벡터", "이차곡선", "도형의 방정식"],
        "미적분": ["미분법", "수열의 극한", "적분법", "다항함수의 미분법", "다항함수의 적분법", "함수의 극한과 연속"],
        "함수": ["함수", "지수함수와 로그함수", "삼각함수"],
        "함수와 수열": ["함수", "지수함수와 로그함수", "삼각함수", "수열", "수열의 극한", "함수의 극한과 연속"],
        "문자와 식": ["다항식", "방정식과 부등식", "집합과 명제"],
        "문자와 식(대수)": ["다항식", "방정식과 부등식", "집합과 명제"],
    }

    new_cids, new_cnames = [], []
    for idx, row in df_p.iterrows():
        p_code = str(row["problem_code"])
        school = row["school"]
        grade = str(row["grade"])
        cat = row["category"]

        if school == "중학교":
            base_mask = df_valid_c["level"] == "중등"
            if p_code.startswith("S3_") and cat in MID_DOMAIN_MAP:
                cand_mask = base_mask & df_valid_c["top_chapter"].isin(MID_DOMAIN_MAP[cat])
            else:
                cand_mask = base_mask
        else:
            base_mask = df_valid_c["level"] == "고등"
            if p_code.startswith("S3_") and grade == "1학년":
                g1_mask = base_mask & df_valid_c["semester"].isin(["고등-수학-상", "고등-수학-하"])
                if cat in HIGH_DOMAIN_MAP:
                    cand_mask = g1_mask & df_valid_c["top_chapter"].isin(HIGH_DOMAIN_MAP[cat])
                else:
                    cand_mask = g1_mask
            elif cat in HIGH_DOMAIN_MAP:
                cand_mask = base_mask & df_valid_c["top_chapter"].isin(HIGH_DOMAIN_MAP[cat])
            else:
                cand_mask = base_mask

        cand_indices = np.where(cand_mask.values)[0]
        if len(cand_indices) == 0:
            cand_indices = np.where(base_mask.values)[0]

        sims = cosine_similarity(p_vecs[idx], c_vecs[cand_indices])[0]
        best_idx = cand_indices[sims.argmax()]
        new_cids.append(int(df_valid_c.loc[best_idx, "concept_id"]))
        new_cnames.append(df_valid_c.loc[best_idx, "name"])

    remapped_cnt = int((df_p["concept_id"].values != np.array(new_cids)).sum())
    df_p["concept_id"] = new_cids
    df_p["concept_name"] = new_cnames
    df_p = df_p.drop(columns=["search_doc"])

    # 저장
    df_c.to_csv(CONCEPTS_PATH, index=False, encoding="utf-8-sig")
    df_p.to_csv(PROBLEMS_PATH, index=False, encoding="utf-8-sig")

    print("=== 데이터 무결성 보정 완료 ===")
    print(f"1. math_concepts 리터럴 \\n 제거: {nl_fixed}건")
    print(f"2. 손상/누락 불량 문항 제거: {removed_cnt}건 ({before_total} -> {len(df_p)}건)")
    print(f"3. category 오분류 교정: {cat_fixed}건")
    print(f"4. 주관식 choices 정리: {sa_choices_fixed}건 / answer 원문자 제거: {sa_ans_fixed}건")
    print(f"5. concept_id 도메인 기반 재매핑 변경: {remapped_cnt}건")
    print(f"\n최종 정제 문항 수: {len(df_p):,}건")


if __name__ == "__main__":
    run_fix()