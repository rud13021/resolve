package com.ssafy.resolve.domain.board.dto;

import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.Arrays;

/**
 * 게시글 목록 정렬 (GET /api/boards?sort=). 어느 정렬이든 공지(is_notice)가 맨 위에 온다.
 * LATEST: 최신순 · LIKES: 좋아요 많은 순, 같으면 최신순
 */
public enum BoardSort {
    LATEST("latest"),
    LIKES("likes");

    private final String value;

    BoardSort(String value) {
        this.value = value;
    }

    /** 쿼리 파라미터 · MyBatis 조건에 쓰는 소문자 값 */
    public String value() {
        return value;
    }

    /** 생략하면 최신순. 목록에 없는 값이면 400 (INVALID_INPUT, field = "sort") */
    public static BoardSort from(String sort) {
        if (sort == null || sort.isBlank()) {
            return LATEST;
        }
        String trimmed = sort.strip();
        return Arrays.stream(values())
                .filter(s -> s.value.equalsIgnoreCase(trimmed))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT,
                        "정렬은 latest 또는 likes 중에서 골라 주세요.", "sort"));
    }
}
