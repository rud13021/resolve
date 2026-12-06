package com.ssafy.resolve.global.common;

import java.util.List;

/**
 * 페이징 응답 공통 포맷. page 는 0부터 시작한다.
 * 사용 예: PageResponse.of(list, page, size, totalCount)
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {
    public static <T> PageResponse<T> of(List<T> content, int page, int size, long totalElements) {
        int totalPages = size == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        return new PageResponse<>(content, page, size, totalElements, totalPages, page + 1 < totalPages);
    }
}
