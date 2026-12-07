package com.ssafy.resolve.domain.dashboard.service;

import com.ssafy.resolve.domain.dashboard.dto.CategoryBalanceResponse;
import com.ssafy.resolve.domain.dashboard.dto.DailyTrendResponse;
import com.ssafy.resolve.domain.dashboard.dto.DashboardOverviewResponse;
import com.ssafy.resolve.domain.dashboard.dto.DashboardSummaryResponse;
import com.ssafy.resolve.domain.dashboard.dto.WeakConceptResponse;
import com.ssafy.resolve.domain.dashboard.mapper.DashboardMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final DashboardMapper dashboardMapper;
    private final MemberMapper memberMapper;
    private final ProblemMapper problemMapper;

    public DashboardOverviewResponse getOverview(Long memberId) {
        return new DashboardOverviewResponse(
                getSummary(memberId),
                getCategoryBalances(memberId),
                getWeakConcepts(memberId),
                getRecentTrends(memberId)
        );
    }

    public DashboardSummaryResponse getSummary(Long memberId) {
        Map<String, Object> stats = dashboardMapper.findSummaryStats(memberId);
        Map<String, Object> vision = dashboardMapper.findVisionSummary(memberId);
        Member member = memberMapper.findById(memberId);

        int totalSolved = toInt(stats.get("totalSolvedCount"));
        int totalCorrect = toInt(stats.get("totalCorrectCount"));
        int todaySolved = toInt(stats.get("todaySolvedCount"));
        int unresolvedWrong = toInt(stats.get("unresolvedWrongCount"));
        int resolvedWrong = toInt(stats.get("resolvedWrongCount"));
        int dailyGoal = (member != null && member.getDailyGoalCount() != null && member.getDailyGoalCount() > 0)
                ? member.getDailyGoalCount() : 5;

        double overallAccuracy = totalSolved == 0 ? 0.0 : round1(totalCorrect * 100.0 / totalSolved);
        double dailyGoalRate = Math.min(100.0, round1(todaySolved * 100.0 / dailyGoal));
        int streakDays = calculateStreakDays(dashboardMapper.findRecentStudyDatesDesc(memberId));

        int visionCount = toInt(vision.get("visionGradingCount"));
        Double avgPartial = vision.get("avgVisionPartialScore") != null
                ? ((Number) vision.get("avgVisionPartialScore")).doubleValue() : null;

        return new DashboardSummaryResponse(
                totalSolved, totalCorrect, overallAccuracy,
                todaySolved, dailyGoal, dailyGoalRate,
                streakDays, unresolvedWrong, resolvedWrong,
                avgPartial, visionCount
        );
    }

    public List<CategoryBalanceResponse> getCategoryBalances(Long memberId) {
        return dashboardMapper.findCategoryBalances(memberId).stream()
                .map(row -> {
                    int solved = toInt(row.get("solvedCount"));
                    int correct = toInt(row.get("correctCount"));
                    double accuracy = solved == 0 ? 0.0 : round1(correct * 100.0 / solved);
                    Double avgPartial = row.get("avgPartialScore") != null
                            ? ((Number) row.get("avgPartialScore")).doubleValue() : null;
                    int visionCount = toInt(row.get("visionCount"));
                    String diagnosisTag = diagnoseCategory(accuracy, avgPartial);
                    return new CategoryBalanceResponse(
                            (String) row.get("category"),
                            solved, correct, accuracy, avgPartial, visionCount, diagnosisTag
                    );
                })
                .toList();
    }

    public List<WeakConceptResponse> getWeakConcepts(Long memberId) {
        return dashboardMapper.findWeakConcepts(memberId, 5).stream()
                .map(row -> {
                    Integer conceptId = toInt(row.get("conceptId"));
                    int wrongCount = toInt(row.get("wrongCount"));
                    int solvedCount = toInt(row.get("solvedCount"));
                    double accuracy = solvedCount == 0
                            ? 0.0 : round1((solvedCount - wrongCount) * 100.0 / solvedCount);

                    // 지식그래프에서 가장 깊은 뿌리 선수 개념 1개 추출
                    List<Map<String,Object>> tree = problemMapper.findConceptTreeWithStatus(conceptId, memberId);
                    Map<String, Object> deepestPrereq = tree.stream()
                            .filter(node -> toInt(node.get("depth")) >= 1)
                            .reduce((first, second) -> second)
                            .orElse(null);

                    return new WeakConceptResponse(
                            conceptId,
                            (String) row.get("conceptName"),
                            (String) row.get("semester"),
                            (String) row.get("category"),
                            wrongCount,
                            solvedCount,
                            accuracy,
                            deepestPrereq != null ? toInt(deepestPrereq.get("conceptId")) : null,
                            deepestPrereq != null ? (String) deepestPrereq.get("name") : null,
                            deepestPrereq != null ? (String) deepestPrereq.get("semester") : null
                    );
                })
                .toList();
    }

    public List<DailyTrendResponse> getRecentTrends(Long memberId) {
        Map<LocalDate, DailyTrendResponse> byDate = new HashMap<>();
        for (Map<String, Object> row : dashboardMapper.findDailyTrends(memberId, 6)) {
            LocalDate date = toLocalDate(row.get("studyDate"));
            byDate.put(date, new DailyTrendResponse(
                    date, toInt(row.get("solvedCount")), toInt(row.get("correctCount"))
            ));
        }

        LocalDate today = LocalDate.now();
        List<DailyTrendResponse> result = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            result.add(byDate.getOrDefault(day, new DailyTrendResponse(day, 0, 0)));
        }
        return result;
    }

    private String diagnoseCategory(double accuracy, Double avgPartial) {
        if (avgPartial != null && accuracy < 60.0 && avgPartial >= 70.0) {
            return "개념 이해 양호 · 계산 실수 교정 우선";
        }
        if (avgPartial != null && avgPartial < 50.0) {
            return "풀이 과정 막힘 · 선수 개념 복습 필요";
        }
        if (accuracy >= 80.0) {
            return "안정권";
        }
        if (accuracy >= 50.0) {
            return "유형 숙련 중";
        }
        return "기초 개념 집중 보완 필요";
    }

    private int calculateStreakDays(List<LocalDate> datesDesc) {
        if (datesDesc == null || datesDesc.isEmpty()) {
            return 0;
        }
        LocalDate expected = LocalDate.now();
        if (!datesDesc.get(0).equals(expected)) {
            expected = expected.minusDays(1);
            if (!datesDesc.get(0).equals(expected)) {
                return 0;
            }
        }
        int streak = 0;
        for (LocalDate date : datesDesc) {
            if (date.equals(expected)) {
                streak++;
                expected = expected.minusDays(1);
            } else {
                break;
            }
        }
        return streak;
    }

    private int toInt(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate ld) {
            return ld;
        }
        if (value instanceof Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return LocalDate.parse(value.toString());
    }
}