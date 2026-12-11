package com.ssafy.resolve.domain.member.dto;

import java.time.LocalDateTime;
import java.util.regex.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * member 테이블 1행과 매핑되는 객체 (MyBatis 조회/저장용).
 * 컨트롤러 응답에는 비밀번호가 포함되지 않은 MemberResponse 를 사용한다.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Member {

    public static final String ROLE_USER = "ROLE_USER";
    public static final String ROLE_ADMIN = "ROLE_ADMIN";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";
    /** 관리자 정지. 탈퇴(INACTIVE)와 다른 상태이며, 본인이 계정 복구로 풀 수 없다. */
    public static final String STATUS_SUSPENDED = "SUSPENDED";

    /** 가입 방식. LOCAL = 이메일 · 비밀번호, GOOGLE = Google 계정 (비밀번호 없음) */
    public static final String PROVIDER_LOCAL = "LOCAL";
    public static final String PROVIDER_GOOGLE = "GOOGLE";

    /**
     * 로그인 아이디 규칙: 영문 소문자로 시작, 영문 소문자 · 숫자 · 밑줄(_), 4~20자.
     * '@' 를 허용하지 않아 로그인 입력값이 이메일인지 아이디인지 구분할 수 있다.
     * 프론트 constants/member.js 의 LOGIN_ID_PATTERN 과 같은 규칙.
     */
    public static final String LOGIN_ID_REGEX = "^[a-z][a-z0-9_]{3,19}$";
    public static final String LOGIN_ID_MESSAGE = "아이디는 영문 소문자로 시작하는 4~20자의 영문 소문자 · 숫자 · 밑줄(_)로 입력해 주세요.";

    /**
     * 탈퇴한 회원의 글 · 댓글 작성자 표시용 닉네임.
     * 일반 회원이 이 닉네임을 쓰면 탈퇴 회원과 구분할 수 없으므로 가입 · 수정에서 막는다.
     * 변경 시 함께 수정할 위치: BoardMapper.xml 의 sql "writerNickname"(CommentMapper.xml 도 이것을 include),
     * frontend/src/constants/member.js 의 RESERVED_NICKNAMES
     */
    public static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";

    /** 예약어 비교 전에 지우는 문자: 공백류(\s, \p{Z})와 보이지 않는 문자(U+200B~U+200D, U+FEFF). 프론트와 같은 규칙. */
    private static final Pattern NICKNAME_IGNORABLE = Pattern.compile("[\\s\\p{Z}\\u200B-\\u200D\\uFEFF]");

    private static final String RESERVED_NICKNAME_KEY = normalizeNickname(WITHDRAWN_NICKNAME);

    /** "탈퇴한회원", "탈퇴한  회원", 중간에 U+200B 를 넣은 값처럼 공백 · 보이지 않는 문자만 다른 변형도 예약어로 본다. */
    public static boolean isReservedNickname(String nickname) {
        return nickname != null && RESERVED_NICKNAME_KEY.equals(normalizeNickname(nickname));
    }

    private static String normalizeNickname(String nickname) {
        return NICKNAME_IGNORABLE.matcher(nickname).replaceAll("");
    }

    private Long memberId;
    private String email;
    /** 로그인 아이디. Google 로 가입한 회원과 아이디 도입 전에 가입한 회원은 null */
    private String loginId;
    private String password;
    private String provider;
    private String providerId;
    private String name;
    private String nickname;
    private String schoolLevel;
    private String grade;
    private String targetLevel;
    private Integer dailyGoalCount;
    private String role;
    private String status;
    /** 정지 사유 · 시각 · 처리한 관리자 ID (정지 중일 때만 값이 있다) */
    private String suspendedReason;
    private LocalDateTime suspendedAt;
    private Long suspendedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public boolean isActive() {
        return STATUS_ACTIVE.equals(status);
    }

    /** 본인이 탈퇴한 계정 (복구 가능) */
    public boolean isWithdrawn() {
        return STATUS_INACTIVE.equals(status);
    }

    /** 관리자가 정지한 계정 (로그인 · 복구 · 기존 토큰 모두 거절) */
    public boolean isSuspended() {
        return STATUS_SUSPENDED.equals(status);
    }

    /** Google 로 가입한 회원은 비밀번호가 없다. (비밀번호 로그인 · 변경 불가) */
    public boolean hasPassword() {
        return password != null;
    }
}
