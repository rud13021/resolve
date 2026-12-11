package com.ssafy.resolve.global.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 실패 응답의 data. 오류가 특정 입력 필드 때문이거나, 코드로 구분해야 하는 오류일 때만 내려간다. (그 밖의 실패는 data 가 null)
 * 프론트는 field 로 어느 입력란 아래에 메시지를 보여 줄지 정하고, code 로 같은 상태 코드의 오류를 구분한다.
 *
 * @param field 요청 본문 · 쿼리의 필드 이름 (예: "email", "newPassword"). 없으면 응답에서 빠진다.
 * @param code  ErrorCode 이름 (예: "WITHDRAWN_PASSWORD_ACCOUNT"). ErrorCode 가 codeExposed 일 때만 들어가고, 없으면 응답에서 빠진다.
 * @param reason 오류에 덧붙이는 사유 (예: SUSPENDED_ACCOUNT 의 정지 사유). 본인 확인이 끝난 경우에만 넣고, 없으면 응답에서 빠진다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorDetail(String field, String code, String reason) {

    public ErrorDetail(String field) {
        this(field, null, null);
    }

    public ErrorDetail(String field, String code) {
        this(field, code, null);
    }
}
