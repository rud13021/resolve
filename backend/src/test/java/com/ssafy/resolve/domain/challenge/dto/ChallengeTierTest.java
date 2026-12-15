package com.ssafy.resolve.domain.challenge.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.resolve.domain.challenge.dto.ChallengeTier.Threshold;
import org.junit.jupiter.api.Test;

/** 등급 기준값 (설계 §14-3, T-G1) */
class ChallengeTierTest {

    // T-G1: 목표 1 → 모든 단계가 1 이라 마스터만
    @Test
    void 목표_1이면_마스터만() {
        assertThat(ChallengeTier.thresholds(1)).containsExactly(new Threshold("MASTER", 1));
    }

    // T-G1: 목표 2 → 브론즈 1 · 실버 1 → 실버, 골드 2 · 마스터 2 → 마스터
    @Test
    void 목표_2면_실버_마스터() {
        assertThat(ChallengeTier.thresholds(2))
                .containsExactly(new Threshold("SILVER", 1), new Threshold("MASTER", 2));
    }

    // T-G1: 목표 3 → 1 · 2 · 3 · 3
    @Test
    void 목표_3이면_브론즈_실버_마스터() {
        assertThat(ChallengeTier.thresholds(3)).containsExactly(
                new Threshold("BRONZE", 1), new Threshold("SILVER", 2), new Threshold("MASTER", 3));
    }

    // T-G1: 목표 4 → 1 · 2 · 3 · 4 (겹침 없음)
    @Test
    void 목표_4면_네_단계() {
        assertThat(ChallengeTier.thresholds(4)).containsExactly(new Threshold("BRONZE", 1),
                new Threshold("SILVER", 2), new Threshold("GOLD", 3), new Threshold("MASTER", 4));
    }

    // T-G1: 목표 21 (로컬 레거시 챌린지) → 6 · 11 · 16 · 21, 8 → 브론즈 · 5 → 없음
    @Test
    void 목표_21() {
        assertThat(ChallengeTier.thresholds(21)).extracting(Threshold::count).containsExactly(6, 11, 16, 21);
        assertThat(ChallengeTier.of(8, 21)).isEqualTo("BRONZE");
        assertThat(ChallengeTier.of(5, 21)).isNull();
    }

    // T-G1: 목표 500 → 125 · 250 · 375 · 500
    @Test
    void 목표_500() {
        assertThat(ChallengeTier.thresholds(500)).extracting(Threshold::count).containsExactly(125, 250, 375, 500);
        assertThat(ChallengeTier.of(500, 500)).isEqualTo("MASTER");
        assertThat(ChallengeTier.of(374, 500)).isEqualTo("SILVER");
    }

    // T-G3: (from, to] 에서 지난 단계
    @Test
    void 여러_단계를_한_번에_지나면_모두_돌려준다() {
        assertThat(ChallengeTier.crossed(0, 16, 21)).extracting(Threshold::tier)
                .containsExactly("BRONZE", "SILVER", "GOLD");
        assertThat(ChallengeTier.crossed(6, 10, 21)).isEmpty();
        assertThat(ChallengeTier.crossed(5, 6, 21)).extracting(Threshold::tier).containsExactly("BRONZE");
    }
}
