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

    /**
     * 탈퇴한 회원의 글 · 댓글 작성자 표시용 닉네임 (BoardMapper.xml · CommentMapper.xml 과 동일).
     * 일반 회원이 이 닉네임을 쓰면 탈퇴 회원과 구분할 수 없으므로 가입 · 수정에서 막는다.
     */
    public static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";

    public static boolean isReservedNickname(String nickname) {
        return nickname != null && WITHDRAWN_NICKNAME.equals(nickname.strip());
    }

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
