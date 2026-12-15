package com.ssafy.resolve.domain.challenge.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 챌린지 등급 (설계 §14-3, Q16 · Q17). 목표 대비 고정 비율: 브론즈 25% · 실버 50% · 골드 75% · 마스터 100%(= 완주).
 * 기준값 = CEIL(target × 비율), 최소 1. 앞 단계와 기준값이 같으면 높은 단계만 남긴다.
 * current_count 가 줄지 않으므로 등급도 내려가지 않는다.
 */
public enum ChallengeTier {
    BRONZE(25),
    SILVER(50),
    GOLD(75),
    MASTER(100);

    private final int percent;

    ChallengeTier(int percent) {
        this.percent = percent;
    }

    /** 단계 1개의 기준값 */
    public record Threshold(String tier, int count) {
    }

    /** 이 단계에 닿는 진행 값 (겹침 제거 전) */
    public int rawThreshold(int target) {
        int count = (int) ((target * (long) percent + 99) / 100);
        return Math.max(count, 1);
    }

    /** 목표에 맞춘 단계 목록 (낮은 단계부터, 겹치는 단계는 높은 쪽만) */
    public static List<Threshold> thresholds(int target) {
        List<Threshold> result = new ArrayList<>();
        ChallengeTier[] tiers = values();
        for (int i = 0; i < tiers.length; i++) {
            int count = tiers[i].rawThreshold(target);
            if (i + 1 < tiers.length && tiers[i + 1].rawThreshold(target) == count) {
                continue;
            }
            result.add(new Threshold(tiers[i].name(), count));
        }
        return result;
    }

    /** 현재 등급. 브론즈 전이면 null */
    public static String of(int current, int target) {
        String reached = null;
        for (Threshold t : thresholds(target)) {
            if (current >= t.count()) {
                reached = t.tier();
            }
        }
        return reached;
    }

    /** (from, to] 사이에서 새로 지난 단계 (낮은 단계부터) */
    public static List<Threshold> crossed(int from, int to, int target) {
        return thresholds(target).stream().filter(t -> t.count() > from && t.count() <= to).toList();
    }
}
