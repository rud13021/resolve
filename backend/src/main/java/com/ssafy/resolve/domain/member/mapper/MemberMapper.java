package com.ssafy.resolve.domain.member.mapper;

import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberAuthStatus;
import com.ssafy.resolve.domain.member.dto.MemberProfileUpdate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberMapper {

    int insert(Member member);

    Member findById(Long memberId);

    Member findByEmail(String email);

    /** 아이디로 회원 조회. 아이디가 없는 회원(Google 가입 · 기존 회원)은 조회되지 않는다. */
    Member findByLoginId(String loginId);

    /** 소셜 계정으로 가입한 회원 조회 (provider = GOOGLE, providerId = Google sub) */
    Member findByProvider(@Param("provider") String provider, @Param("providerId") String providerId);

    boolean existsByEmail(String email);

    boolean existsByLoginId(String loginId);

    /** excludeMemberId 가 null 이 아니면 해당 회원은 제외하고 검사한다 (내 정보 수정 시 본인 닉네임 제외). */
    boolean existsByNickname(@Param("nickname") String nickname, @Param("excludeMemberId") Long excludeMemberId);

    int updateProfile(MemberProfileUpdate update);

    /** 아이디가 없는 회원에게만 아이디를 넣는다. 이미 아이디가 있으면 0 을 반환한다. */
    int updateLoginId(@Param("memberId") Long memberId, @Param("loginId") String loginId);

    int updatePassword(@Param("memberId") Long memberId, @Param("password") String password);

    /** 탈퇴 · 복구용 상태 변경. 정지(SUSPENDED)된 회원은 바뀌지 않는다(0 반환). */
    int updateStatus(@Param("memberId") Long memberId, @Param("status") String status);

    /** 회원 상태 · 역할만 조회 (JWT 필터용, 요청마다 한 번). 없는 회원이면 null */
    MemberAuthStatus findAuthStatusById(Long memberId);
}
