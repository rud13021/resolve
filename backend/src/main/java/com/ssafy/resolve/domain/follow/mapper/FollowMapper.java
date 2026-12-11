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
     * followedByMe 는 viewerId(로그인한 회원) 기준이며, viewerId 가 null 이면 모두 false 다.
     */
    List<FollowMemberResponse> findFollowings(@Param("memberId") Long memberId, @Param("viewerId") Long viewerId,
                                              @Param("size") int size, @Param("offset") long offset);

    /** memberId 를 팔로우하는 (활성) 회원 목록 한 페이지. followedByMe 규칙은 findFollowings 와 같다. */
    List<FollowMemberResponse> findFollowers(@Param("memberId") Long memberId, @Param("viewerId") Long viewerId,
                                             @Param("size") int size, @Param("offset") long offset);

    long countFollowings(Long memberId);

    long countFollowers(Long memberId);
}
