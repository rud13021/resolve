package com.ssafy.resolve.domain.challenge.service.rule;

import java.time.LocalDate;

/**
 * 진행도를 움직이는 학습 사건 1건 (설계 §14-5). 사건이 생긴 곳(문제 제출 · 쌍둥이 극복)과 같은 트랜잭션에서 만든다.
 *
 * @param category 영역 판정에 쓸 문제 영역 (문제 제출: 제출한 문제, 오답 극복: 원래 오답 문제)
 * @param problemId 문제 제출만. 오답 극복은 null
 * @param correct 문제 제출만. 오답 극복은 false
 * @param today 사건 날짜 (KST, Clock 기준)
 */
public record ProgressEvent(Kind kind, Long memberId, Long sourceDetailId, Long problemId, String category,
                            boolean correct, LocalDate today) {

    public enum Kind {
        /** 문제 제출 (F1301 · 진단 · 쌍둥이 문제 제출) */
        PROBLEM_SUBMITTED,
        /** 오답노트 쌍둥이 극복 (is_resolved 0 → 1) */
        WRONG_NOTE_RESOLVED
    }

    public static ProgressEvent problemSubmitted(Long memberId, Long detailId, Long problemId, String category,
                                                 boolean correct, LocalDate today) {
        return new ProgressEvent(Kind.PROBLEM_SUBMITTED, memberId, detailId, problemId, category, correct, today);
    }

    public static ProgressEvent wrongNoteResolved(Long memberId, Long wrongDetailId, String originalCategory,
                                                  LocalDate today) {
        return new ProgressEvent(Kind.WRONG_NOTE_RESOLVED, memberId, wrongDetailId, null, originalCategory, false,
                today);
    }
}
