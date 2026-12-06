package com.ssafy.resolve.domain.member.mapper;

import com.ssafy.resolve.domain.member.dto.Member;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberMapper {

    int insert(Member member);

    Member findById(Long memberId);

    Member findByEmail(String email);

    boolean existsByEmail(String email);

    /** excludeMemberId 가 null 이 아니면 해당 회원은 제외하고 검사한다 (내 정보 수정 시 본인 닉네임 제외). */
    boolean existsByNickname(@Param("nickname") String nickname, @Param("excludeMemberId") Long excludeMemberId);

    int updateProfile(Member member);

    int updatePassword(@Param("memberId") Long memberId, @Param("password") String password);

    int updateStatus(@Param("memberId") Long memberId, @Param("status") String status);
}
