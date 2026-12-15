package com.ssafy.resolve.domain.follow.service;

import com.ssafy.resolve.domain.follow.dto.FollowListResponse;
import com.ssafy.resolve.domain.follow.dto.FollowMemberResponse;
import com.ssafy.resolve.domain.follow.dto.FollowType;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FollowService {

    /** 목록 한 페이지의 최대 크기 (게시글 목록과 같다) */
    static final int MAX_PAGE_SIZE = 100;

    private final FollowMapper followMapper;
    private final MemberMapper memberMapper;
    private final MemberService memberService;

    /** F1311 팔로우 추가 — 자기 자신 · 중복 · 탈퇴 회원 팔로우 방지 */
    @Transactional
    public void follow(Long memberId, Long targetId) {
        memberService.getActiveMember(memberId);
        if (memberId.equals(targetId)) {
            throw new BusinessException(ErrorCode.CANNOT_FOLLOW_SELF);
        }
        validateTargetActive(targetId);
        if (followMapper.exists(memberId, targetId)) {
            throw new BusinessException(ErrorCode.ALREADY_FOLLOWING);
        }
        try {
            followMapper.insert(memberId, targetId);
        } catch (DuplicateKeyException e) {
            // 동시에 두 번 요청된 경우 (uk_follow_pair)
            throw new BusinessException(ErrorCode.ALREADY_FOLLOWING);
        }
    }

    /** F1311 팔로우 취소 */
    @Transactional
    public void unfollow(Long memberId, Long targetId) {
        memberService.getActiveMember(memberId);
        if (followMapper.delete(memberId, targetId) == 0) {
            throw new BusinessException(ErrorCode.FOLLOW_NOT_FOUND);
        }
    }

    /** F1311 팔로워 삭제 — 나를 팔로우한 회원(followerId)과의 관계를 끊는다. 관계가 없으면 404 */
    @Transactional
    public void removeFollower(Long memberId, Long followerId) {
        memberService.getActiveMember(memberId);
        if (followMapper.delete(followerId, memberId) == 0) {
            throw new BusinessException(ErrorCode.FOLLOW_NOT_FOUND);
        }
    }

    /** F1311 내 팔로잉 / 팔로워 목록 (탈퇴 회원 제외, 페이징) */
    public FollowListResponse getMyFollows(Long memberId, FollowType type, String keyword, int page, int size) {
        memberService.getActiveMember(memberId);
        return buildFollowList(memberId, memberId, type, keyword, page, size);
    }

    /**
     * F1311 다른 회원의 팔로잉 / 팔로워 목록 (비로그인도 조회 가능, 탈퇴 회원 제외, 페이징).
     * 대상 회원이 없거나 탈퇴했으면 404. 각 회원의 followedByMe 는 로그인한 회원 기준이다.
     * @param loginMemberId 로그인하지 않았으면 null
     */
    public FollowListResponse getFollows(Long targetId, Long loginMemberId, FollowType type, String keyword,
                                         int page, int size) {
        validateTargetActive(targetId);
        return buildFollowList(targetId, loginMemberId, type, keyword, page, size);
    }

    /**
     * followingCount · followerCount 는 검색과 상관없는 전체 수(탭에 보이는 숫자)이고,
     * members 의 totalElements 는 닉네임 검색까지 적용한 수다.
     */
    private FollowListResponse buildFollowList(Long targetId, Long viewerId, FollowType type, String keyword,
                                               int page, int size) {
        String safeKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        long offset = (long) safePage * safeSize;

        long followingCount = followMapper.countFollowings(targetId);
        long followerCount = followMapper.countFollowers(targetId);
        boolean follower = type == FollowType.FOLLOWER;
        List<FollowMemberResponse> members = follower
                ? followMapper.findFollowers(targetId, viewerId, safeKeyword, safeSize, offset)
                : followMapper.findFollowings(targetId, viewerId, safeKeyword, safeSize, offset);

        long total;
        if (safeKeyword == null) {
            total = follower ? followerCount : followingCount;
        } else {
            total = follower
                    ? followMapper.countFollowersByKeyword(targetId, safeKeyword)
                    : followMapper.countFollowingsByKeyword(targetId, safeKeyword);
        }

        return new FollowListResponse(
                type.name().toLowerCase(),
                followingCount,
                followerCount,
                PageResponse.of(members, safePage, safeSize, total));
    }

    private void validateTargetActive(Long targetId) {
        Member target = memberMapper.findById(targetId);
        // 정지된 회원도 팔로우 대상이 될 수 있다. (탈퇴한 회원만 없는 회원으로 본다)
        if (target == null || target.isWithdrawn()) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
    }
}
