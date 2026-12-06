package com.ssafy.resolve.domain.member.dto;

import java.time.LocalDateTime;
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
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    private Long memberId;
    private String email;
    private String password;
    private String name;
    private String nickname;
    private String schoolLevel;
    private String grade;
    private String targetLevel;
    private Integer dailyGoalCount;
    private String role;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public boolean isActive() {
        return STATUS_ACTIVE.equals(status);
    }
}
