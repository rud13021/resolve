package com.ssafy.resolve.global.common;

/**
 * 공통 JSON 응답 포맷 (docs/api_spec.md 1. 공통 규칙)
 * 성공: { "success": true,  "data": { ... }, "message": "요청이 처리되었습니다." }
 * 실패: { "success": false, "data": null,    "message": "오류 사유 메시지" }
 */
public record ApiResponse<T>(boolean success, T data, String message) {

    private static final String DEFAULT_SUCCESS_MESSAGE = "요청이 처리되었습니다.";

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, DEFAULT_SUCCESS_MESSAGE);
    }

    public static <T> ApiResponse<T> ok(T data, String message) {
        return new ApiResponse<>(true, data, message);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null, DEFAULT_SUCCESS_MESSAGE);
    }

    public static ApiResponse<Void> fail(String message) {
        return new ApiResponse<>(false, null, message);
    }
}
