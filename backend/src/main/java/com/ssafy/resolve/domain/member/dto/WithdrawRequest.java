package com.ssafy.resolve.domain.member.dto;

/**
 * 회원 탈퇴 (F1309) 본인 확인.
 * 이메일 · 비밀번호로 가입한 회원은 현재 비밀번호가 필요하다. (비었으면 CURRENT_PASSWORD_REQUIRED, 틀리면 PASSWORD_MISMATCH)
 * Google 로 가입한 회원은 비밀번호가 없어 보내지 않아도 된다. (보내도 쓰지 않는다)
 */
public record WithdrawRequest(String currentPassword) {
}
