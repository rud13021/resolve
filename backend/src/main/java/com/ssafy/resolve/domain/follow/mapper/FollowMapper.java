package com.ssafy.resolve.domain.follow.mapper;

import com.ssafy.resolve.domain.follow.dto.FollowMemberResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FollowMapper {

    int insert(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

    int delete(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

    boolean exists(@Param("followerId") Long followerId, @Param("followingId") Long followingId);

    /**
     * memberId 가 팔로우하는 (활성) 회원 목록 한 페이지. 최근 팔로우 순.
     * followedByMe · followsMe 는 viewerId(로그인한 회원) 기준이며, viewerId 가 null 이면 모두 false 다.
     * keyword 가 있으면 닉네임 부분 일치로 좁힌다. (없으면 null)
     */
    List<FollowMemberResponse> findFollowings(@Param("memberId") Long memberId, @Param("viewerId") Long viewerId,
                                              @Param("keyword") String keyword,
                                              @Param("size") int size, @Param("offset") long offset);

    /** memberId 를 팔로우하는 (활성) 회원 목록 한 페이지. followedByMe · keyword 규칙은 findFollowings 와 같다. */
    List<FollowMemberResponse> findFollowers(@Param("memberId") Long memberId, @Param("viewerId") Long viewerId,
                                             @Param("keyword") String keyword,
                                             @Param("size") int size, @Param("offset") long offset);

    /** 전체 팔로잉 수 (프로필 · 목록 탭에 보이는 숫자) */
    long countFollowings(Long memberId);

    /** 전체 팔로워 수 */
    long countFollowers(Long memberId);

    /** 닉네임 검색 결과의 팔로잉 수 (페이지 계산용) */
    long countFollowingsByKeyword(@Param("memberId") Long memberId, @Param("keyword") String keyword);

    /** 닉네임 검색 결과의 팔로워 수 (페이지 계산용) */
    long countFollowersByKeyword(@Param("memberId") Long memberId, @Param("keyword") String keyword);
}
