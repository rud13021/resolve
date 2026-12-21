package com.ssafy.resolve.domain.member.controller;

import com.ssafy.resolve.domain.member.dto.LoginIdRequest;
import com.ssafy.resolve.domain.member.dto.MemberProfileResponse;
import com.ssafy.resolve.domain.member.dto.MemberResponse;
import com.ssafy.resolve.domain.member.dto.MemberSearchResponse;
import com.ssafy.resolve.domain.member.dto.MemberUpdateRequest;
import com.ssafy.resolve.domain.member.dto.WithdrawRequest;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원", description = "내 프로필 · 학습 목표 관리 (F1307 ~ F1309), 회원 공개 프로필")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(summary = "내 프로필 조회", description = "F1307 · 내 프로필 및 학습 목표를 조회합니다.")
    @GetMapping("/me")
    public ApiResponse<MemberResponse> getMe(@LoginMember Long memberId) {
        return ApiResponse.ok(memberService.getMe(memberId));
    }

    @Operation(summary = "회원 검색",
            description = "닉네임 부분 일치 · 로그인하지 않아도 검색할 수 있습니다. 검색어는 2자 이상(아니면 400, data.field = keyword). "
                    + "탈퇴 · 정지 회원은 나오지 않습니다. 같은 닉네임 → 검색어로 시작 → 팔로워 많은 순")
    @GetMapping("/search")
    public ApiResponse<PageResponse<MemberSearchResponse>> searchMembers(
            @RequestParam(required = false) String keyword,
            @LoginMember(required = false) Long loginMemberId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(memberService.searchMembers(keyword, loginMemberId, page, size));
    }

    @Operation(summary = "회원 공개 프로필 조회",
            description = "닉네임 · 학교급 · 학습 목표 · 팔로잉/팔로워 수와 내가 팔로우 중인지(followedByMe)를 반환합니다. 로그인 없이도 조회할 수 있습니다.")
    @GetMapping("/{memberId}")
    public ApiResponse<MemberProfileResponse> getProfile(@PathVariable Long memberId,
                                                         @LoginMember(required = false) Long loginMemberId) {
        return ApiResponse.ok(memberService.getProfile(memberId, loginMemberId));
    }

    @Operation(summary = "내 정보 수정",
            description = "F1308 · 보낸 필드만 수정합니다. 비밀번호 변경 시 currentPassword 와 newPassword 를 함께 보냅니다.")
    @PutMapping("/me")
    public ApiResponse<MemberResponse> updateMe(@LoginMember Long memberId,
                                                @Valid @RequestBody MemberUpdateRequest request) {
        return ApiResponse.ok(memberService.updateMe(memberId, request), "회원 정보가 수정되었습니다.");
    }

    @Operation(summary = "아이디 설정",
            description = "아이디 없이 가입한 회원이 로그인에 쓸 아이디를 한 번만 정합니다. 정한 뒤에는 바꿀 수 없고, Google 가입 회원은 설정할 수 없습니다.")
    @PutMapping("/me/login-id")
    public ApiResponse<MemberResponse> setLoginId(@LoginMember Long memberId,
                                                  @Valid @RequestBody LoginIdRequest request) {
        return ApiResponse.ok(memberService.setLoginId(memberId, request.loginId()), "아이디가 설정되었습니다.");
    }

    @Operation(summary = "회원 탈퇴",
            description = "F1309 · 계정을 비활성화(INACTIVE)합니다. 다시 로그인하면 가입한 이메일로 받은 인증번호로 계정을 복구할 수 있습니다. (F1310 복구) "
                    + "이메일 · 비밀번호 가입 회원은 본문 { currentPassword } 로 본인 확인을 합니다(비었으면 CURRENT_PASSWORD_REQUIRED, 틀리면 PASSWORD_MISMATCH, 모두 400 · data.field = currentPassword). "
                    + "Google 가입 회원은 본문 없이 보낼 수 있습니다.")
    @DeleteMapping("/me")
    public ApiResponse<Void> withdraw(@LoginMember Long memberId,
                                      @RequestBody(required = false) WithdrawRequest request) {
        memberService.withdraw(memberId, request != null ? request.currentPassword() : null);
        return ApiResponse.ok(null, "회원 탈퇴가 완료되었습니다.");
    }
}
