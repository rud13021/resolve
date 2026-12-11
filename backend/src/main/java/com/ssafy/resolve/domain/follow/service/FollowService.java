package com.ssafy.resolve.domain.follow.service;

import com.ssafy.resolve.domain.follow.dto.FollowListResponse;
import com.ssafy.resolve.domain.follow.dto.FollowMemberResponse;
import com.ssafy.resolve.domain.follow.dto.FollowType;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FollowService {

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

    /** F1311 내 팔로잉 / 팔로워 목록 (탈퇴 회원 제외) */
    public FollowListResponse getMyFollows(Long memberId, FollowType type) {
        memberService.getActiveMember(memberId);
        List<FollowMemberResponse> members = type == FollowType.FOLLOWER
                ? followMapper.findFollowers(memberId)
                : followMapper.findFollowings(memberId);
        return new FollowListResponse(
                type.name().toLowerCase(),
                followMapper.countFollowings(memberId),
                followMapper.countFollowers(memberId),
                members);
    }

    private void validateTargetActive(Long targetId) {
        Member target = memberMapper.findById(targetId);
        // 정지된 회원도 팔로우 대상이 될 수 있다. (탈퇴한 회원만 없는 회원으로 본다)
        if (target == null || target.isWithdrawn()) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
    }
}
