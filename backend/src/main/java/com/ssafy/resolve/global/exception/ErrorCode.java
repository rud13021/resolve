package com.ssafy.resolve.global.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 서비스 전역 에러 코드. 도메인별 에러는 이 enum 에 추가한다.
 * 오류가 특정 입력 필드 때문이면 세 번째 인자로 필드 이름을 적는다. → 응답 data.field 로 내려가 프론트가 그 입력란 아래에 표시한다.
 */
@Getter
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않거나 만료된 토큰입니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 HTTP 메서드입니다."),
    CONFLICT(HttpStatus.CONFLICT, "이미 존재하는 데이터입니다."),
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "업로드 가능한 파일 크기(10MB)를 초과했습니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),

    // 회원 · 인증
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일입니다.", "email"),
    DUPLICATE_LOGIN_ID(HttpStatus.CONFLICT, "이미 사용 중인 아이디입니다.", "loginId"),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다.", "nickname"),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "아이디(이메일) 또는 비밀번호가 일치하지 않습니다."),
    INACTIVE_MEMBER(HttpStatus.UNAUTHORIZED, "탈퇴했거나 존재하지 않는 회원입니다."),
    /**
     * 로그인에서 비밀번호까지 맞았지만 탈퇴한 계정일 때. 프론트는 이 403 을 보고 복구할지 묻는다.
     * 같은 403 인 정지(SUSPENDED_ACCOUNT)와 구분하도록 data.code 를 내려 준다.
     */
    WITHDRAWN_MEMBER(HttpStatus.FORBIDDEN, "탈퇴한 계정입니다. 계정을 복구하면 다시 이용할 수 있습니다.", null, true),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    /**
     * 관리자가 정지한 계정. 로그인 · 계정 복구(비밀번호 · Google 토큰으로 본인 확인이 된 뒤)와
     * 정지 전에 받은 토큰으로 보낸 요청(JWT 필터)을 모두 거절한다. 프론트가 탈퇴(403 WITHDRAWN_MEMBER)와 구분하도록 data.code 를 내려 준다.
     */
    SUSPENDED_ACCOUNT(HttpStatus.FORBIDDEN, "이용이 정지된 계정입니다.", null, true),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "현재 비밀번호가 일치하지 않습니다.", "currentPassword"),
    CURRENT_PASSWORD_REQUIRED(HttpStatus.BAD_REQUEST, "비밀번호를 변경하려면 현재 비밀번호를 입력해야 합니다.", "currentPassword"),
    NEW_PASSWORD_REQUIRED(HttpStatus.BAD_REQUEST, "새 비밀번호를 입력해 주세요.", "newPassword"),
    RESERVED_NICKNAME(HttpStatus.BAD_REQUEST, "사용할 수 없는 닉네임입니다.", "nickname"),
    LOGIN_ID_ALREADY_SET(HttpStatus.CONFLICT, "아이디는 한 번 정하면 바꿀 수 없습니다.", "loginId"),
    LOGIN_ID_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "Google 계정으로 가입한 회원은 아이디를 설정할 수 없습니다."),
    PASSWORD_NOT_SET(HttpStatus.BAD_REQUEST, "Google 계정으로 가입한 회원은 비밀번호를 변경할 수 없습니다."),
    /** 비밀번호 찾기. 가입 여부는 check-email 로도 알 수 있으므로 같은 정책으로 알려 준다. */
    PASSWORD_RESET_EMAIL_NOT_FOUND(HttpStatus.NOT_FOUND, "가입하지 않은 이메일입니다.", "email"),
    PASSWORD_RESET_GOOGLE_ACCOUNT(HttpStatus.BAD_REQUEST,
            "Google 계정으로 가입한 회원은 비밀번호가 없어요. Google 로그인을 이용해 주세요.", "email"),

    // 이메일 인증번호 (회원가입 · 탈퇴 계정 복구 · 비밀번호 재설정)
    EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "이메일 인증을 완료해 주세요.", "code"),
    EMAIL_CODE_NOT_REQUESTED(HttpStatus.BAD_REQUEST, "인증번호를 먼저 받아 주세요.", "code"),
    EMAIL_CODE_EXPIRED(HttpStatus.BAD_REQUEST, "인증번호가 만료되었습니다. 인증번호를 다시 받아 주세요.", "code"),
    EMAIL_CODE_ATTEMPTS_EXCEEDED(HttpStatus.BAD_REQUEST, "인증번호를 5회 틀렸습니다. 인증번호를 다시 받아 주세요.", "code"),
    EMAIL_CODE_MISMATCH(HttpStatus.BAD_REQUEST, "인증번호가 일치하지 않습니다.", "code"),
    EMAIL_CODE_TOO_SOON(HttpStatus.TOO_MANY_REQUESTS, "인증번호를 방금 보냈습니다. 잠시 후 다시 받아 주세요."),
    MAIL_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "메일 발송이 아직 설정되지 않았습니다."),
    MAIL_SEND_FAILED(HttpStatus.BAD_GATEWAY, "인증 메일을 보내지 못했습니다. 잠시 후 다시 시도해 주세요."),
    ACCOUNT_ALREADY_ACTIVE(HttpStatus.CONFLICT, "탈퇴한 계정이 아닙니다. 그대로 로그인해 주세요."),

    // Google 로그인
    GOOGLE_LOGIN_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "Google 로그인이 아직 설정되지 않았습니다."),
    GOOGLE_LOGIN_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "Google 인증 서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    INVALID_GOOGLE_TOKEN(HttpStatus.UNAUTHORIZED, "Google 인증에 실패했습니다. 다시 시도해 주세요."),
    GOOGLE_EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "이메일 인증이 완료된 Google 계정만 사용할 수 있습니다."),
    EMAIL_REGISTERED_WITH_PASSWORD(HttpStatus.CONFLICT,
            "이미 이메일과 비밀번호로 가입된 계정입니다. 이메일로 로그인해 주세요."),
    /**
     * Google 로 들어왔는데 같은 이메일로 이메일 · 비밀번호 가입했다가 탈퇴한 계정이 있을 때.
     * Google 이 이메일 소유를 확인해 준 경우에만 쓰므로 탈퇴 사실을 알려 준다.
     * 같은 409 인 EMAIL_REGISTERED_WITH_PASSWORD · DUPLICATE_EMAIL 과 구분하도록 응답 data.code 로 코드 이름을 내려 준다.
     */
    WITHDRAWN_PASSWORD_ACCOUNT(HttpStatus.CONFLICT,
            "이 이메일로 가입했다가 탈퇴한 계정이 있습니다. 이메일과 비밀번호로 로그인하면 계정을 복구할 수 있습니다.",
            null, true),

    // 관리자
    ADMIN_SELF_ACTION(HttpStatus.FORBIDDEN, "자기 자신의 상태는 바꿀 수 없습니다."),
    ADMIN_TARGET_PROTECTED(HttpStatus.FORBIDDEN, "다른 관리자의 상태는 바꿀 수 없습니다."),
    INVALID_MEMBER_STATUS(HttpStatus.BAD_REQUEST, "회원 상태는 ACTIVE 또는 SUSPENDED 로만 바꿀 수 있습니다.", "status"),
    SUSPEND_REASON_REQUIRED(HttpStatus.BAD_REQUEST, "정지 사유를 입력해 주세요.", "reason"),
    WITHDRAWN_MEMBER_STATUS_LOCKED(HttpStatus.CONFLICT, "탈퇴한 회원의 상태는 바꿀 수 없습니다."),
    MEMBER_STATUS_CHANGED(HttpStatus.CONFLICT, "회원 정보가 그사이 바뀌어 처리하지 못했습니다. 다시 조회해 주세요."),

    // 팔로우
    CANNOT_FOLLOW_SELF(HttpStatus.BAD_REQUEST, "자기 자신은 팔로우할 수 없습니다."),
    ALREADY_FOLLOWING(HttpStatus.CONFLICT, "이미 팔로우한 회원입니다."),
    FOLLOW_NOT_FOUND(HttpStatus.NOT_FOUND, "팔로우하지 않은 회원입니다."),
    INVALID_FOLLOW_TYPE(HttpStatus.BAD_REQUEST, "type 은 following 또는 follower 여야 합니다."),

    // 문제
    PROBLEM_NOT_FOUND(HttpStatus.NOT_FOUND, "문제를 찾을 수 없습니다."),

    // 신고 (게시글 · 댓글 · 문제 오류)
    REPORT_OWN_CONTENT(HttpStatus.BAD_REQUEST, "내가 쓴 글 · 댓글은 신고할 수 없습니다."),
    REPORT_DUPLICATE(HttpStatus.CONFLICT, "이미 신고한 글 · 댓글입니다."),
    REPORT_TARGET_HIDDEN(HttpStatus.CONFLICT, "이미 관리자가 숨긴 댓글입니다."),
    REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "신고 내역을 찾을 수 없습니다."),
    REPORT_NOT_PENDING(HttpStatus.CONFLICT, "처리할 대기 중 신고가 없습니다. 목록을 다시 불러와 주세요."),
    REPORT_TARGET_GONE(HttpStatus.CONFLICT, "신고 대상이 이미 삭제되어 숨김 · 복구 · 작성자 정지를 할 수 없습니다."),
    PROBLEM_REPORT_DUPLICATE(HttpStatus.CONFLICT, "이 문제에 대해 처리 중인 오류 신고가 이미 있습니다."),
    PROBLEM_REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "문제 오류 신고를 찾을 수 없습니다."),
    PROBLEM_REPORT_ALREADY_HANDLED(HttpStatus.CONFLICT, "이미 처리된 오류 신고입니다."),
    /** 관리자 강제 종료: 오늘 시작했거나 시작 전이면 기간을 어제로 당길 수 없다 */
    CHALLENGE_CLOSE_NOT_ALLOWED(HttpStatus.CONFLICT, "오늘 시작했거나 시작 전인 챌린지는 종료할 수 없어요. 삭제해 주세요."),
    SITE_NOTICE_NOT_FOUND(HttpStatus.NOT_FOUND, "공지 배너를 찾을 수 없습니다."),
    BANNED_WORD_NOT_FOUND(HttpStatus.NOT_FOUND, "금칙어를 찾을 수 없습니다."),
    BANNED_WORD_DUPLICATE(HttpStatus.CONFLICT, "이미 등록된 금칙어입니다.", "word"),
    /** 게시글 · 댓글에 금칙어가 들어 있다. 어떤 단어인지는 알려 주지 않는다. data.code 로 다른 400 과 구분한다. */
    BANNED_WORD_INCLUDED(HttpStatus.BAD_REQUEST, "사용할 수 없는 표현이 들어 있어요. 내용을 고쳐 주세요.", null, true),

    // 관리자 문제 데이터 관리
    PROBLEM_NO_CHANGES(HttpStatus.BAD_REQUEST, "바꿀 내용이 없습니다."),
    PROBLEM_TEXT_REQUIRED(HttpStatus.BAD_REQUEST, "문제 본문을 입력해 주세요.", "questionText"),
    PROBLEM_ANSWER_REQUIRED(HttpStatus.BAD_REQUEST, "정답을 입력해 주세요.", "answer"),
    PROBLEM_CHOICE_ANSWER_INVALID(HttpStatus.BAD_REQUEST, "객관식 정답은 ①~⑤ 중 하나로 입력해 주세요.", "answer"),
    PROBLEM_CHOICES_REQUIRED(HttpStatus.BAD_REQUEST, "객관식 문제는 보기를 비울 수 없습니다.", "choices"),
    PROBLEM_CHOICES_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "주관식 문제에는 보기를 넣을 수 없습니다.", "choices"),

    // 커뮤니티
    BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다."),
    NOT_BOARD_WRITER(HttpStatus.FORBIDDEN, "본인이 작성한 게시글만 수정 · 삭제할 수 있습니다."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다."),
    NOT_COMMENT_WRITER(HttpStatus.FORBIDDEN, "본인이 작성한 댓글만 수정 · 삭제할 수 있습니다."),
    HIDDEN_COMMENT_LOCKED(HttpStatus.FORBIDDEN, "관리자가 숨긴 댓글은 수정할 수 없습니다."),
    /**
     * 좋아요 · 취소가 이미 반영된 상태일 때 (다른 탭에서 눌렀는데 화면이 예전 상태인 경우 등).
     * 같은 409 · 404 인 다른 오류(BOARD_NOT_FOUND 등)와 구분해 화면이 상태를 맞출 수 있도록 data.code 를 내려 준다.
     */
    ALREADY_LIKED(HttpStatus.CONFLICT, "이미 좋아요한 게시글이에요.", null, true),
    LIKE_NOT_FOUND(HttpStatus.NOT_FOUND, "좋아요하지 않은 게시글이에요.", null, true),

    // 커뮤니티 이미지 (docs/design/community_image.md)
    /** 24시간 업로드 수 · 글에 안 붙인 이미지 수 초과. 화면이 다시 시도 버튼 대신 안내만 보이도록 data.code 를 내려 준다. */
    IMAGE_UPLOAD_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS,
            "이미지를 너무 많이 올렸어요. 잠시 후 다시 시도해 주세요.", null, true),
    IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "이미지를 찾을 수 없어요."),
    /** 본문에 없는 · 남이 올린 · 다른 글에 붙은 이미지 표기가 있음 */
    INVALID_IMAGE_REFERENCE(HttpStatus.BAD_REQUEST, "사용할 수 없는 이미지가 들어 있어요. 이미지를 다시 올려 주세요.", "content"),
    /** 글 · 댓글 이미지 개수 초과. 실제 문구는 대상과 한도를 넣어 서비스에서 만든다. */
    TOO_MANY_IMAGES(HttpStatus.BAD_REQUEST, "이미지는 게시글에 10장, 댓글에 2장까지 넣을 수 있어요.", "content"),

    // 챌린지 (F1312 ~ F1313)
    CHALLENGE_NOT_FOUND(HttpStatus.NOT_FOUND, "챌린지를 찾을 수 없어요."),
    NOT_CHALLENGE_CREATOR(HttpStatus.FORBIDDEN, "본인이 연 챌린지만 삭제할 수 있어요."),
    /** 개설자 삭제 거절. 같은 409 인 다른 챌린지 오류와 구분해 "관리자에게 문의" 안내를 보여 주도록 data.code 를 내려 준다. */
    CHALLENGE_HAS_CONTRIBUTIONS(HttpStatus.CONFLICT,
            "다른 참여자의 기록이 있는 챌린지는 삭제할 수 없어요.", null, true),
    CHALLENGE_PARTICIPANT_NOT_FOUND(HttpStatus.NOT_FOUND, "참여하지 않은 챌린지예요."),
    ALREADY_JOINED_CHALLENGE(HttpStatus.CONFLICT, "이미 참여 중인 챌린지예요."),
    CHALLENGE_ENDED(HttpStatus.CONFLICT, "이미 끝난 챌린지예요."),
    CHALLENGE_FULL(HttpStatus.CONFLICT, "정원이 다 찼어요."),
    CHALLENGE_ALREADY_COMPLETED(HttpStatus.CONFLICT, "이미 완주한 챌린지는 참여를 취소할 수 없어요."),
    CHALLENGE_NOT_IN_PROGRESS(HttpStatus.CONFLICT, "참여를 취소한 챌린지예요. 다시 참여해 주세요."),
    CHALLENGE_CREATE_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "진행 중이거나 시작 전인 챌린지는 3개까지 열 수 있어요."),
    CHALLENGE_JOIN_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "챌린지는 동시에 10개까지 참여할 수 있어요."),
    INVALID_CHALLENGE_CATEGORY(HttpStatus.BAD_REQUEST, "대상 영역을 목록에서 골라 주세요.", "category"),
    INVALID_CHALLENGE_PERIOD(HttpStatus.BAD_REQUEST, "기간을 다시 확인해 주세요.", "endDate"),
    INVALID_CHALLENGE_TARGET(HttpStatus.BAD_REQUEST, "목표 수치를 다시 확인해 주세요.", "targetCount"),

	// 문제 · 개념
    CONCEPT_NOT_FOUND(HttpStatus.NOT_FOUND, "수학 개념을 찾을 수 없습니다."),

    // 학습 기록 · 오답노트
    STUDY_LOG_NOT_FOUND(HttpStatus.NOT_FOUND, "학습 기록을 찾을 수 없습니다."),
    NOT_STUDY_LOG_OWNER(HttpStatus.FORBIDDEN, "본인의 학습 기록만 조회 · 수정 · 삭제할 수 있습니다."),
    STUDY_DATE_LOCKED(HttpStatus.CONFLICT, "문제 풀이가 들어 있는 일지는 날짜를 바꿀 수 없습니다.", "studyDate"),
    WRONG_NOTE_NOT_FOUND(HttpStatus.NOT_FOUND, "오답노트 항목을 찾을 수 없습니다."),
    NOT_WRONG_NOTE_OWNER(HttpStatus.FORBIDDEN, "본인의 오답노트만 수정 · 삭제할 수 있습니다."),
    INVALID_WRONG_REASON(HttpStatus.BAD_REQUEST, "오답 원인은 개념부족, 계산실수, 문제오독, 시간부족 중 하나여야 합니다."),
    TWIN_PROBLEM_MISMATCH(HttpStatus.BAD_REQUEST, "동일 개념의 쌍둥이 문제로만 극복 인증을 진행할 수 있습니다."),

    // AI 서버 연동
    AI_SERVER_ERROR(HttpStatus.BAD_GATEWAY, "AI 서버 처리 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),
    AI_REPORT_NO_STUDY_DATA(HttpStatus.BAD_REQUEST, "최근 학습 기록이 없어 주간 리포트를 생성할 수 없습니다."),
    INVALID_IMAGE_FILE(HttpStatus.BAD_REQUEST, "JPG, PNG, WEBP 형식의 이미지 파일만 업로드할 수 있습니다."),
    
    // 결제 · 멤버십 · AI 쿼터
    AI_QUOTA_EXCEEDED(HttpStatus.PAYMENT_REQUIRED,
            "오늘의 무료 AI 사용 횟수(5회)와 보유 크레딧을 모두 사용했습니다. 멤버십 업그레이드 후 계속 이용해 보세요.",
            null, true),
    INVALID_PAYMENT_PLAN(HttpStatus.BAD_REQUEST, "존재하지 않는 결제 상품입니다.", "planCode"),
    PAYMENT_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "토스페이먼츠 결제가 아직 설정되지 않았습니다."),
    PAYMENT_ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "결제 주문 정보를 찾을 수 없습니다."),
    PAYMENT_AMOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "결제 금액이 주문 정보와 일치하지 않습니다."),
    PAYMENT_ALREADY_PROCESSED(HttpStatus.CONFLICT, "이미 처리되었거나 취소된 결제 주문입니다."),
    PAYMENT_CONFIRM_FAILED(HttpStatus.BAD_GATEWAY, "토스페이먼츠 결제 승인에 실패했습니다. 잠시 후 다시 시도해 주세요."),
    PAYMENT_RESULT_UNKNOWN(HttpStatus.GATEWAY_TIMEOUT, "결제 결과를 아직 확인하지 못했습니다. 잠시 후 결과를 다시 확인해 주세요."),
    PAYMENT_CANCEL_FAILED(HttpStatus.BAD_GATEWAY, "토스페이먼츠 결제 취소에 실패했습니다. 잠시 후 다시 시도해 주세요."),
    PAYMENT_CANCEL_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "이미 사용한 크레딧이 포함되어 있어 결제 취소가 불가능합니다.");
	
    private final HttpStatus status;
    private final String message;
    /** 이 오류와 연결된 요청 필드 이름. 특정 필드의 문제가 아니면 null */
    private final String field;
    /**
     * true 면 응답 data.code 로 이 코드의 이름을 내려 준다. 메시지가 아니라 코드로 오류를 구분해야 하는 화면이 있을 때만 켠다.
     * (나머지 오류의 응답 형식은 그대로 둔다)
     */
    private final boolean codeExposed;

    ErrorCode(HttpStatus status, String message) {
        this(status, message, null);
    }

    ErrorCode(HttpStatus status, String message, String field) {
        this(status, message, field, false);
    }

    ErrorCode(HttpStatus status, String message, String field, boolean codeExposed) {
        this.status = status;
        this.message = message;
        this.field = field;
        this.codeExposed = codeExposed;
    }
}
