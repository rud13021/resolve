package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminLearningStatsResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminLearningStatsMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F1332 학습 통계: 영역별 정답률, 정답률이 낮은 개념 TOP 10, 학교급 · 학년별 활성 회원 분포. 집계 값만 돌려준다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminLearningStatsService {

    public static final int DEFAULT_MIN_ATTEMPTS = 10;
    static final int MAX_MIN_ATTEMPTS = 1000;
    static final int WEAK_CONCEPT_LIMIT = 10;
    static final int ACTIVE_DAYS = 30;

    private final AdminLearningStatsMapper adminLearningStatsMapper;
    private final Clock clock;

    /** @param minAttempts 취약 개념에 넣을 최소 풀이 수 (1~1000). 벗어나면 400 (field = minAttempts) */
    public AdminLearningStatsResponse getStats(int minAttempts) {
        if (minAttempts < 1 || minAttempts > MAX_MIN_ATTEMPTS) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "최소 풀이 수(minAttempts)는 1~" + MAX_MIN_ATTEMPTS + " 사이로 입력해 주세요.", "minAttempts");
        }
        LocalDate today = LocalDate.now(clock);
        return new AdminLearningStatsResponse(
                minAttempts,
                ACTIVE_DAYS,
                adminLearningStatsMapper.findCategoryAccuracy(),
                adminLearningStatsMapper.findWeakConcepts(minAttempts, WEAK_CONCEPT_LIMIT),
                adminLearningStatsMapper.findLearnerGroups(today.minusDays(ACTIVE_DAYS - 1L).atStartOfDay()));
    }
}
