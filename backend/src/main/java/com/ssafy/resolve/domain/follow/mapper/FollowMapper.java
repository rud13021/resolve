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

    /** memberId 가 팔로우하는 (활성) 회원 목록 */
    List<FollowMemberResponse> findFollowings(Long memberId);

    /** memberId 를 팔로우하는 (활성) 회원 목록 */
    List<FollowMemberResponse> findFollowers(Long memberId);

    long countFollowings(Long memberId);

    long countFollowers(Long memberId);
}
