package com.ssafy.resolve.domain.member.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 예약 닉네임 판정 (QA 항목 C). 공백 · 보이지 않는 문자만 다른 변형도 예약어로 본다. */
class MemberReservedNicknameTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "탈퇴한 회원",
            " 탈퇴한 회원 ",
            "탈퇴한회원",
            "탈퇴한  회원",
            "탈퇴한​ 회원",
            "탈‌퇴‍한﻿회원",
            "탈퇴한 회원",
            "탈퇴한　회원",
            "탈퇴한\t회원"
    })
    void 예약어_변형은_모두_막는다(String nickname) {
        assertThat(Member.isReservedNickname(nickname)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"영효개발자", "탈퇴한 회원님", "탈퇴 회원", "회원"})
    void 일반_닉네임은_허용한다(String nickname) {
        assertThat(Member.isReservedNickname(nickname)).isFalse();
    }

    @org.junit.jupiter.api.Test
    void null_은_예약어가_아니다() {
        assertThat(Member.isReservedNickname(null)).isFalse();
    }
}
