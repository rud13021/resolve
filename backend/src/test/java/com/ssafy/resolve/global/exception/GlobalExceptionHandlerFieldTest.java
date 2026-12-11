package com.ssafy.resolve.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.resolve.domain.member.dto.MemberUpdateRequest;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.ErrorDetail;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;

/** 오류 응답의 data.field — 어느 입력 필드의 오류인지 프론트에 알려 준다. */
class GlobalExceptionHandlerFieldTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @ParameterizedTest
    @CsvSource({
            "DUPLICATE_EMAIL, email",
            "DUPLICATE_NICKNAME, nickname",
            "RESERVED_NICKNAME, nickname",
            "PASSWORD_MISMATCH, currentPassword",
            "CURRENT_PASSWORD_REQUIRED, currentPassword",
            "NEW_PASSWORD_REQUIRED, newPassword"
    })
    void 필드와_연결된_에러_코드는_field_를_내려준다(ErrorCode errorCode, String field) {
        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleBusiness(new BusinessException(errorCode));

        assertThat(response.getStatusCode()).isEqualTo(errorCode.getStatus());
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().message()).isEqualTo(errorCode.getMessage());
        assertThat(response.getBody().data()).isEqualTo(new ErrorDetail(field));
    }

    @Test
    void 필드와_무관한_에러는_data_가_null_이다() {
        ResponseEntity<ApiResponse<ErrorDetail>> response =
                handler.handleBusiness(new BusinessException(ErrorCode.LOGIN_FAILED));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().data()).isNull();
    }

    @Test
    void codeExposed_인_에러_코드는_data_code_로_코드_이름을_내려준다() throws Exception {
        ResponseEntity<ApiResponse<ErrorDetail>> response =
                handler.handleBusiness(new BusinessException(ErrorCode.WITHDRAWN_PASSWORD_ACCOUNT));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().data()).isEqualTo(new ErrorDetail(null, "WITHDRAWN_PASSWORD_ACCOUNT"));
        // field 가 없으면 JSON 에서 빠지고 code 만 내려간다.
        assertThat(new ObjectMapper().writeValueAsString(response.getBody().data()))
                .isEqualTo("{\"code\":\"WITHDRAWN_PASSWORD_ACCOUNT\"}");
    }

    @Test
    void 그_밖의_에러는_code_를_내려주지_않는다() throws Exception {
        ResponseEntity<ApiResponse<ErrorDetail>> response =
                handler.handleBusiness(new BusinessException(ErrorCode.DUPLICATE_EMAIL));

        assertThat(new ObjectMapper().writeValueAsString(response.getBody().data()))
                .isEqualTo("{\"field\":\"email\"}");
    }

    @Test
    void 예외를_던질_때_필드를_직접_지정할_수_있다() {
        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleBusiness(
                new BusinessException(ErrorCode.INVALID_INPUT, "이메일 형식이 올바르지 않습니다.", "email"));

        assertThat(response.getBody().message()).isEqualTo("이메일 형식이 올바르지 않습니다.");
        assertThat(response.getBody().data()).isEqualTo(new ErrorDetail("email"));
    }

    @Test
    void 검증_실패는_위반한_필드_이름을_내려준다() throws Exception {
        MemberUpdateRequest request = new MemberUpdateRequest(null, null, null, null, null, "current-pw", "short");
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(request, "memberUpdateRequest");
        bindingResult.rejectValue("newPassword", "ValidPassword", "비밀번호는 8~64자로 입력해 주세요.");
        MethodParameter parameter = new MethodParameter(
                GlobalExceptionHandlerFieldTest.class.getDeclaredMethod("update", MemberUpdateRequest.class), 0);

        ResponseEntity<ApiResponse<ErrorDetail>> response =
                handler.handleValidation(new MethodArgumentNotValidException(parameter, bindingResult));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().message()).isEqualTo("비밀번호는 8~64자로 입력해 주세요.");
        assertThat(response.getBody().data()).isEqualTo(new ErrorDetail("newPassword"));
    }

    @Test
    void JSON_형태는_공통_포맷을_유지한다() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();

        assertThat(objectMapper.writeValueAsString(ApiResponse.fail("이미 사용 중인 이메일입니다.", "email")))
                .isEqualTo("{\"success\":false,\"data\":{\"field\":\"email\"},\"message\":\"이미 사용 중인 이메일입니다.\"}");
        assertThat(objectMapper.writeValueAsString(ApiResponse.fail("오류", null)))
                .isEqualTo("{\"success\":false,\"data\":null,\"message\":\"오류\"}");
    }

    /** MethodArgumentNotValidException 을 만들 때 필요한 MethodParameter 용 */
    @SuppressWarnings("unused")
    private void update(MemberUpdateRequest request) {
    }

    @Test
    void 사유가_있는_오류는_data_reason_으로_함께_내려준다() throws Exception {
        ResponseEntity<ApiResponse<ErrorDetail>> response = handler.handleBusiness(
                BusinessException.withReason(ErrorCode.SUSPENDED_ACCOUNT, "운영 정책 위반"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(new ObjectMapper().writeValueAsString(response.getBody().data()))
                .isEqualTo("{\"code\":\"SUSPENDED_ACCOUNT\",\"reason\":\"운영 정책 위반\"}");
    }
}
