package com.ssafy.resolve.domain.member.service;

import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberProfileResponse;
import com.ssafy.resolve.domain.member.dto.MemberProfileUpdate;
import com.ssafy.resolve.domain.member.dto.MemberResponse;
import com.ssafy.resolve.domain.member.dto.MemberSearchResponse;
import com.ssafy.resolve.domain.member.dto.MemberUpdateRequest;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.validation.PasswordPolicy;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    /** 회원 검색 한 페이지의 최대 크기 */
    static final int MAX_PAGE_SIZE = 100;
    /** 회원 검색어 최소 길이 */
    static final int MIN_SEARCH_KEYWORD_LENGTH = 2;

    private final MemberMapper memberMapper;
    private final FollowMapper followMapper;
    private final PasswordEncoder passwordEncoder;

    /** F1307 내 프로필 및 학습 목표 조회 */
    public MemberResponse getMe(Long memberId) {
        return MemberResponse.from(getActiveMember(memberId));
    }

    /**
     * 회원 공개 프로필 조회 (팔로우 버튼 · 팔로워 수 표시용). 탈퇴한 회원이면 404. (정지된 회원은 조회된다)
     * @param loginMemberId 로그인하지 않았으면 null
     */
    /**
     * 회원 검색 (닉네임 부분 일치, 비로그인 가능). 탈퇴 · 정지 회원은 나오지 않는다.
     * 검색어는 앞뒤 공백을 떼고 2자 이상이어야 한다. (아니면 400, data.field = "keyword")
     * @param loginMemberId followedByMe · followsMe 기준. 로그인하지 않았으면 null
     */
    public PageResponse<MemberSearchResponse> searchMembers(String keyword, Long loginMemberId, int page, int size) {
        String trimmed = keyword == null ? "" : keyword.strip();
        if (trimmed.length() < MIN_SEARCH_KEYWORD_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "검색어를 2자 이상 입력해 주세요.", "keyword");
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String likeKeyword = escapeLike(trimmed);

        List<MemberSearchResponse> members = memberMapper.searchByNickname(
                trimmed, likeKeyword, loginMemberId, safeSize, (long) safePage * safeSize);
        return PageResponse.of(members, safePage, safeSize, memberMapper.countByNickname(likeKeyword));
    }

    /** LIKE 의 특수 문자(%, _)와 이스케이프 문자(\)를 글자 그대로 찾도록 바꾼다. */
    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public MemberProfileResponse getProfile(Long targetId, Long loginMemberId) {
        Member target = memberMapper.findById(targetId);
        if (target == null || target.isWithdrawn()) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        boolean me = targetId.equals(loginMemberId);
        boolean followedByMe = loginMemberId != null && !me && followMapper.exists(loginMemberId, targetId);
        boolean followsMe = loginMemberId != null && !me && followMapper.exists(targetId, loginMemberId);

        return new MemberProfileResponse(
                target.getMemberId(),
                target.getNickname(),
                target.getSchoolLevel(),
                target.getGrade(),
                target.getTargetLevel(),
                followMapper.countFollowings(targetId),
                followMapper.countFollowers(targetId),
                followedByMe,
                followsMe,
                me);
    }

    /** F1308 내 정보 수정 (보낸 필드만 반영, 비밀번호 변경은 현재 비밀번호 확인 후) */
    @Transactional
    public MemberResponse updateMe(Long memberId, MemberUpdateRequest request) {
        Member member = getActiveMember(memberId);

        if (Member.isReservedNickname(request.nickname())) {
            throw new BusinessException(ErrorCode.RESERVED_NICKNAME);
        }
        if (request.nickname() != null && !request.nickname().equals(member.getNickname())
                && memberMapper.existsByNickname(request.nickname(), memberId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        // 비밀번호 검증을 먼저 해서, 현재 비밀번호가 틀리면 프로필도 바뀌지 않게 한다.
        // newPassword 를 보냈으면 반드시 변경을 시도한다. (형식은 @ValidPassword 로 이미 검증됨)
        if (request.newPassword() != null) {
            changePassword(member, request.currentPassword(), request.newPassword());
        } else if (StringUtils.hasText(request.currentPassword())) {
            // 현재 비밀번호만 보내면 변경 의도가 있는데 새 비밀번호가 빠진 것이므로, 조용히 무시하지 않고 거절한다.
            throw new BusinessException(ErrorCode.NEW_PASSWORD_REQUIRED);
        }

        // 학년 · 학습 목표: null = 바꾸지 않음, "" 또는 공백 = 지움(NULL), 그 외 = 앞뒤 공백을 뺀 값
        // (빈 값도 "지우기" 라는 변경이므로 hasProfileChanges 가 변경으로 본다)
        if (hasProfileChanges(request)) {
            MemberProfileUpdate changes = MemberProfileUpdate.builder()
                    .memberId(memberId)
                    .nickname(request.nickname())
                    .schoolLevel(request.schoolLevel())
                    .dailyGoalCount(request.dailyGoalCount())
                    .gradeChanged(request.grade() != null)
                    .grade(blankToNull(request.grade()))
                    .targetLevelChanged(request.targetLevel() != null)
                    .targetLevel(blankToNull(request.targetLevel()))
                    .build();
            memberMapper.updateProfile(changes);
        }

        return MemberResponse.from(memberMapper.findById(memberId));
    }

    /**
     * 아이디 설정. 아이디 없이 가입한 회원이 한 번만 정할 수 있고, 정한 뒤에는 바꿀 수 없다.
     * Google 로 가입한 회원은 비밀번호가 없어 아이디로 로그인할 수 없으므로 설정하지 않는다.
     */
    @Transactional
    public MemberResponse setLoginId(Long memberId, String loginId) {
        Member member = getActiveMember(memberId);
        if (!member.hasPassword()) {
            throw new BusinessException(ErrorCode.LOGIN_ID_NOT_ALLOWED);
        }
        if (member.getLoginId() != null) {
            throw new BusinessException(ErrorCode.LOGIN_ID_ALREADY_SET);
        }
        if (memberMapper.existsByLoginId(loginId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
        }
        // 조회와 저장 사이에 다른 요청이 먼저 아이디를 넣었으면 0행이 된다.
        if (memberMapper.updateLoginId(memberId, loginId) == 0) {
            throw new BusinessException(ErrorCode.LOGIN_ID_ALREADY_SET);
        }
        return MemberResponse.from(memberMapper.findById(memberId));
    }

    /**
     * F1309 회원 탈퇴 (Soft Delete: status = 'INACTIVE')
     * 비밀번호가 있는 회원(이메일 가입)은 현재 비밀번호로 본인 확인을 한다. 비었거나 틀리면 상태를 바꾸지 않고 거절한다.
     * Google 가입 회원은 비밀번호가 없어 확인하지 않는다. (화면의 "탈퇴" 입력 확인만 거친다 · Google 재인증은 하지 않음)
     */
    @Transactional
    public void withdraw(Long memberId, String currentPassword) {
        Member member = getActiveMember(memberId);
        if (member.hasPassword()) {
            if (!StringUtils.hasText(currentPassword)) {
                throw new BusinessException(ErrorCode.CURRENT_PASSWORD_REQUIRED, "탈퇴하려면 현재 비밀번호를 입력해 주세요.");
            }
            // 72바이트를 넘는 입력은 BCrypt 비교 시 예외가 나므로, 비교하지 않고 불일치로 처리한다. (비밀번호 변경과 같다)
            if (!PasswordPolicy.isWithinBcryptLimit(currentPassword)
                    || !passwordEncoder.matches(currentPassword, member.getPassword())) {
                throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
            }
        }
        memberMapper.updateStatus(memberId, Member.STATUS_INACTIVE);
    }

    /**
     * 활성 회원 조회. 토큰은 유효하지만 탈퇴했거나 없는 회원이면 401 로 응답해 재로그인을 유도한다.
     * 다른 도메인에서 "로그인 회원이 실제로 활성 상태인지" 확인할 때도 사용한다.
     */
    public Member getActiveMember(Long memberId) {
        Member member = memberMapper.findById(memberId);
        if (member == null || !member.isActive()) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }
        return member;
    }

    private boolean hasProfileChanges(MemberUpdateRequest request) {
        return request.nickname() != null || request.schoolLevel() != null || request.grade() != null
                || request.targetLevel() != null || request.dailyGoalCount() != null;
    }

    /** 앞뒤 공백을 빼고, 남는 글자가 없으면 null (DB 에는 NULL 로 저장) */
    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.strip() : null;
    }

    private void changePassword(Member member, String currentPassword, String newPassword) {
        if (!member.hasPassword()) {
            throw new BusinessException(ErrorCode.PASSWORD_NOT_SET);
        }
        if (!StringUtils.hasText(currentPassword)) {
            throw new BusinessException(ErrorCode.CURRENT_PASSWORD_REQUIRED);
        }
        // 72바이트를 넘는 입력은 BCrypt 비교 시 예외가 나므로, 비교하지 않고 불일치로 처리한다.
        if (!PasswordPolicy.isWithinBcryptLimit(currentPassword)
                || !passwordEncoder.matches(currentPassword, member.getPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }
        memberMapper.updatePassword(member.getMemberId(), passwordEncoder.encode(newPassword));
    }
}
