package com.ssafy.resolve.domain.dashboard.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.dashboard.dto.CategoryBalanceResponse;
import com.ssafy.resolve.domain.dashboard.dto.DailyTrendResponse;
import com.ssafy.resolve.domain.dashboard.dto.DashboardSummaryResponse;
import com.ssafy.resolve.domain.dashboard.dto.WeakConceptResponse;
import com.ssafy.resolve.domain.dashboard.mapper.DashboardMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private DashboardMapper dashboardMapper;
    @Mock
    private MemberMapper memberMapper;
    @Mock
    private ProblemMapper problemMapper;

    private DashboardService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardService(dashboardMapper, memberMapper, problemMapper);
    }

    @Test
    @DisplayName("대시보드 요약: 정답률·일일 목표 달성률·연속 학습일·Vision 평균 점수를 정확히 계산한다")
    void getSummary_calculatesAccuracyGoalRateAndStreak() {
        LocalDate today = LocalDate.now();
        when(dashboardMapper.findSummaryStats(1L)).thenReturn(Map.of(
                "totalSolvedCount", 10,
                "totalCorrectCount", 7,
                "todaySolvedCount", 3,
                "unresolvedWrongCount", 2,
                "resolvedWrongCount", 1
        ));
        when(dashboardMapper.findVisionSummary(1L)).thenReturn(Map.of(
                "visionGradingCount", 4,
                "avgVisionPartialScore", 82.5
        ));
        Member member = mock(Member.class);
        when(member.getDailyGoalCount()).thenReturn(5);
        when(memberMapper.findById(1L)).thenReturn(member);
        when(dashboardMapper.findRecentStudyDatesDesc(1L)).thenReturn(List.of(
                today,
                today.minusDays(1),
                today.minusDays(3)
        ));

        DashboardSummaryResponse result = dashboardService.getSummary(1L);

        assertThat(result).isEqualTo(new DashboardSummaryResponse(
                10, 7, 70.0,
                3, 5, 60.0,
                2, 2, 1,
                82.5, 4
        ));
    }

    @Test
    @DisplayName("영역별 밸런스: 정답률은 낮고 Vision 부분점수가 높으면 계산 실수 교정 우선으로 진단한다")
    void getCategoryBalances_diagnosesCalculationMistakeAndStable() {
        Map<String, Object> calcMistakeRow = new HashMap<>();
        calcMistakeRow.put("category", "함수");
        calcMistakeRow.put("solvedCount", 10);
        calcMistakeRow.put("correctCount", 5);
        calcMistakeRow.put("avgPartialScore", 80.0);
        calcMistakeRow.put("visionCount", 2);

        Map<String, Object> stableRow = new HashMap<>();
        stableRow.put("category", "기하");
        stableRow.put("solvedCount", 10);
        stableRow.put("correctCount", 9);
        stableRow.put("avgPartialScore", null);
        stableRow.put("visionCount", 0);

        when(dashboardMapper.findCategoryBalances(1L)).thenReturn(List.of(calcMistakeRow, stableRow));

        List<CategoryBalanceResponse> result = dashboardService.getCategoryBalances(1L);

        assertThat(result).containsExactly(
                new CategoryBalanceResponse("함수", 10, 5, 50.0, 80.0, 2, "개념 이해 양호 · 계산 실수 교정 우선"),
                new CategoryBalanceResponse("기하", 10, 9, 90.0, null, 0, "안정권")
        );
    }

    @Test
    @DisplayName("취약 개념 TOP 5: 지식 그래프에서 가장 깊은 뿌리 선수 개념을 함께 반환한다")
    void getWeakConcepts_extractsDeepestPrerequisite() {
        when(dashboardMapper.findWeakConcepts(1L, 5)).thenReturn(List.of(Map.of(
                "conceptId", 100,
                "conceptName", "이차함수",
                "semester", "중등-중3-1학기",
                "category", "함수",
                "wrongCount", 3,
                "solvedCount", 5
        )));
        when(problemMapper.findConceptTreeWithStatus(100, 1L)).thenReturn(List.of(
                Map.of("conceptId", 100, "name", "이차함수", "semester", "중등-중3-1학기", "depth", 0),
                Map.of("conceptId", 50, "name", "일차함수", "semester", "중등-중2-1학기", "depth", 1),
                Map.of("conceptId", 10, "name", "좌표평면과 그래프", "semester", "중등-중1-1학기", "depth", 2)
        ));

        List<WeakConceptResponse> result = dashboardService.getWeakConcepts(1L);

        assertThat(result).containsExactly(new WeakConceptResponse(
                100, "이차함수", "중등-중3-1학기", "함수",
                3, 5, 40.0,
                10, "좌표평면과 그래프", "중등-중1-1학기"
        ));
    }

    @Test
    @DisplayName("최근 7일 추이: 풀이 기록이 없는 날짜는 0건으로 채워 7일 연속 반환한다")
    void getRecentTrends_fillsMissingDaysWithZero() {
        LocalDate today = LocalDate.now();
        when(dashboardMapper.findDailyTrends(1L, 6)).thenReturn(List.of(
                Map.of("studyDate", today, "solvedCount", 4, "correctCount", 3)
        ));

        List<DailyTrendResponse> result = dashboardService.getRecentTrends(1L);

        assertThat(result).hasSize(7);
        assertThat(result.get(0)).isEqualTo(new DailyTrendResponse(today.minusDays(6), 0, 0));
        assertThat(result.get(6)).isEqualTo(new DailyTrendResponse(today, 4, 3));
    }
}