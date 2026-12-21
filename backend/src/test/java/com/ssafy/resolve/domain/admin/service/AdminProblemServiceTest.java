package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminProblemDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemReportResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemUpdateRequest;
import com.ssafy.resolve.domain.admin.mapper.AdminProblemMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 관리자 문제 데이터 관리 · 오류 신고 처리 (F1320, F1326). 매퍼는 모킹한다. */
class AdminProblemServiceTest {

    private AdminProblemMapper mapper;
    private AdminProblemService service;
    private AdminAuditService audit;

    @BeforeEach
    void setUp() {
        mapper = mock(AdminProblemMapper.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        audit = mock(AdminAuditService.class);
        service = new AdminProblemService(mapper, audit, clock);
        when(mapper.findDetailById(1L)).thenReturn(problem(1L, "객관식", "① 1 ② 2 ③ 3", "②", "해설"));
        when(mapper.findDetailById(2L)).thenReturn(problem(2L, "주관식", null, "12", null));
    }

    private static AdminProblemDetailResponse problem(Long id, String type, String choices, String answer,
                                                      String solution) {
        return new AdminProblemDetailResponse(id, "P" + id, "중학교", "1학년", "1학기", "수와 연산", type, "중", "성취기준",
                "본문 $x$", choices, answer, solution, 10, "개념", true, 0, 0, 0);
    }

    private static AdminProblemUpdateRequest update(String text, String choices, String answer, String solution) {
        return new AdminProblemUpdateRequest(text, choices, answer, solution);
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 보낸_칸만_바꾸고_나머지는_현재_값을_그대로_쓴다() {
        service.updateProblem(100L, 1L, update(null, null, " ④ ", ""));

        // 정답은 다듬어 저장하고, 빈 해설은 지운다(null)
        verify(mapper).updateContent(1L, "본문 $x$", "① 1 ② 2 ③ 3", "④", null);
        // 활동 로그에는 바뀐 칸 이름과 정답 전후만 남긴다 (해설 원문은 남기지 않는다)
        verify(audit).record(100L, AdminActionType.PROBLEM_UPDATE, 1L, AdminAuditService.detail(
                "problemCode", "P1",
                "changedFields", List.of("answer", "solution"),
                "answer", AdminAuditService.detail("before", "②", "after", "④")));
    }

    @Test
    void 활성_상태가_바뀔_때만_저장하고_로그를_남긴다() {
        service.setActive(100L, 1L, true);
        verify(mapper, never()).updateActive(anyLong(), anyBoolean());

        service.setActive(100L, 1L, false);
        verify(mapper).updateActive(1L, false);
        verify(audit).record(100L, AdminActionType.PROBLEM_DEACTIVATE, 1L, AdminAuditService.detail("problemCode", "P1"));
    }

    @Test
    void 바뀐_것이_없으면_400() {
        assertError(() -> service.updateProblem(100L, 1L, update(null, null, null, null)), ErrorCode.PROBLEM_NO_CHANGES);
        assertError(() -> service.updateProblem(100L, 1L, update("본문 $x$", null, "②", null)), ErrorCode.PROBLEM_NO_CHANGES);
        verify(mapper, never()).updateContent(anyLong(), any(), any(), any(), any());
    }

    @Test
    void 본문_정답은_비울_수_없고_객관식_정답은_동그라미_숫자만() {
        assertError(() -> service.updateProblem(100L, 1L, update("  ", null, null, null)), ErrorCode.PROBLEM_TEXT_REQUIRED);
        assertError(() -> service.updateProblem(100L, 2L, update(null, null, " ", null)), ErrorCode.PROBLEM_ANSWER_REQUIRED);
        assertError(() -> service.updateProblem(100L, 1L, update(null, null, "2", null)),
                ErrorCode.PROBLEM_CHOICE_ANSWER_INVALID);
    }

    @Test
    void 객관식_보기는_비울_수_없고_주관식에는_보기를_넣을_수_없다() {
        assertError(() -> service.updateProblem(100L, 1L, update(null, " ", null, null)), ErrorCode.PROBLEM_CHOICES_REQUIRED);
        assertError(() -> service.updateProblem(100L, 2L, update(null, "① 1", null, null)),
                ErrorCode.PROBLEM_CHOICES_NOT_ALLOWED);

        // 주관식 정답은 자유 형식
        service.updateProblem(100L, 2L, update(null, "", "x=2", null));
        verify(mapper).updateContent(2L, "본문 $x$", null, "x=2", null);
    }

    @Test
    void 없는_문제는_404() {
        assertError(() -> service.getProblem(9L), ErrorCode.PROBLEM_NOT_FOUND);
        assertError(() -> service.setActive(100L, 9L, false), ErrorCode.PROBLEM_NOT_FOUND);
        verify(mapper, never()).updateActive(anyLong(), anyBoolean());
    }

    @Test
    void 난이도_유형이_정해진_값이_아니면_400() {
        assertError(() -> service.getProblems(null, null, null, "최상", null, null, null, null, null, 0, 20),
                ErrorCode.INVALID_INPUT);
        assertError(() -> service.getProblems(null, null, null, null, "서술형", null, null, null, null, 0, 20),
                ErrorCode.INVALID_INPUT);
    }

    @Test
    void 오류_신고는_없으면_404_이미_처리됐으면_409() {
        assertError(() -> service.handleReport(100L, 5L, "RESOLVED"), ErrorCode.PROBLEM_REPORT_NOT_FOUND);

        when(mapper.findReportById(5L)).thenReturn(mock(AdminProblemReportResponse.class));
        when(mapper.handleReport(eq(5L), anyString(), anyLong(), any())).thenReturn(0);
        assertError(() -> service.handleReport(100L, 5L, "RESOLVED"), ErrorCode.PROBLEM_REPORT_ALREADY_HANDLED);
        verify(audit, never()).record(any(), any(AdminActionType.class), any(), any());
    }
}
