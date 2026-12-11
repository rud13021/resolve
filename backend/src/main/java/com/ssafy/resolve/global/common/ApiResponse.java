package com.ssafy.resolve.global.common;

/**
 * 공통 JSON 응답 포맷 (docs/api_spec.md 1. 공통 규칙)
 * 성공: { "success": true,  "data": { ... }, "message": "요청이 처리되었습니다." }
 * 실패: { "success": false, "data": null,    "message": "오류 사유 메시지" }
 * 실패(특정 입력 필드의 오류): { "success": false, "data": { "field": "email" }, "message": "오류 사유 메시지" }
 * 실패(코드로 구분하는 오류): { "success": false, "data": { "code": "WITHDRAWN_PASSWORD_ACCOUNT" }, "message": "…" }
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

    /** 특정 입력 필드 때문에 실패한 경우. field 가 null 이면 data 도 null 로 내려간다. */
    public static ApiResponse<ErrorDetail> fail(String message, String field) {
        return fail(message, field, null);
    }

    /** field · code 중 하나라도 있으면 data 로 내려가고, 둘 다 없으면 data 는 null 이다. */
    public static ApiResponse<ErrorDetail> fail(String message, String field, String code) {
        return fail(message, field, code, null);
    }

    /** reason 은 오류에 덧붙이는 사유 (예: 정지 사유). field · code · reason 이 모두 없으면 data 는 null 이다. */
    public static ApiResponse<ErrorDetail> fail(String message, String field, String code, String reason) {
        ErrorDetail detail = field != null || code != null || reason != null
                ? new ErrorDetail(field, code, reason)
                : null;
        return new ApiResponse<>(false, detail, message);
    }
}
