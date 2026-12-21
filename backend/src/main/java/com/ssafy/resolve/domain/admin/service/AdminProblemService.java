package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminProblemActiveResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemQualityResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemReportResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminProblemSummaryResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemUpdateRequest;
import com.ssafy.resolve.domain.admin.mapper.AdminProblemMapper;
import com.ssafy.resolve.domain.report.dto.ReportStatus;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** F1320 관리자 문제 데이터 관리 (목록 · 상세 · 활성 · 내용 수정), F1326 문제 오류 신고 처리, F1327 품질 지표 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminProblemService {

    static final String TYPE_CHOICE = "객관식";
    static final String TYPE_SUBJECTIVE = "주관식";
    static final int QUALITY_MIN_ATTEMPTS = 10;
    static final int QUALITY_MAX_CORRECT_RATE = 10;
    static final int QUALITY_LIMIT = 20;

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> CHOICE_ANSWERS = Set.of("①", "②", "③", "④", "⑤");
    private static final Set<String> DIFFICULTIES = Set.of("하", "중", "상");
    private static final Set<String> PROBLEM_TYPES = Set.of(TYPE_CHOICE, TYPE_SUBJECTIVE);

    private final AdminProblemMapper adminProblemMapper;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    /** 문제 목록 (문제 번호순). 난이도 · 유형이 정해진 값이 아니면 400 */
    public PageResponse<AdminProblemSummaryResponse> getProblems(String school, String grade, String category,
                                                                 String difficulty, String problemType,
                                                                 Integer conceptId, Boolean active,
                                                                 Boolean reported, String keyword,
                                                                 int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        AdminProblemSearchCondition condition = new AdminProblemSearchCondition(
                text(school), text(grade), text(category),
                allowed(difficulty, DIFFICULTIES), allowed(problemType, PROBLEM_TYPES),
                conceptId, active, reported, text(keyword),
                safeSize, (long) safePage * safeSize);
        List<AdminProblemSummaryResponse> problems = adminProblemMapper.findAll(condition);
        long total = adminProblemMapper.countAll(condition);
        return PageResponse.of(problems, safePage, safeSize, total);
    }

    /** 문제 상세 (비활성 포함). 없으면 404 */
    public AdminProblemDetailResponse getProblem(Long problemId) {
        AdminProblemDetailResponse problem = adminProblemMapper.findDetailById(problemId);
        if (problem == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        return problem;
    }

    /** 활성 / 비활성. 비활성 문제는 문제 은행 목록 · 추천 · 진단 · 산책로에서 빠지지만, 이미 연결된 기록에서는 계속 보인다. */
    @Transactional
    public AdminProblemActiveResponse setActive(Long adminId, Long problemId, boolean active) {
        AdminProblemDetailResponse current = getProblem(problemId);
        if (current.active() == active) {
            return new AdminProblemActiveResponse(problemId, active);
        }
        adminProblemMapper.updateActive(problemId, active);
        adminAuditService.record(adminId, active ? AdminActionType.PROBLEM_ACTIVATE : AdminActionType.PROBLEM_DEACTIVATE,
                problemId, AdminAuditService.detail("problemCode", current.problemCode()));
        return new AdminProblemActiveResponse(problemId, active);
    }

    /**
     * 문제 내용 수정 (questionText · choices · answer · solution 만). 보낸 칸만 바꾼다.
     * 보낸 값이 모두 지금과 같거나 아무것도 보내지 않으면 400 (PROBLEM_NO_CHANGES).
     * 정답을 바꿔도 이미 채점된 풀이 기록(study_log_detail.is_correct)은 다시 채점하지 않는다.
     * 활동 로그(PROBLEM_UPDATE)에는 바뀐 칸 이름과 정답 전후만 남긴다. (본문 · 보기 · 해설 원문은 남기지 않는다)
     */
    @Transactional
    public AdminProblemDetailResponse updateProblem(Long adminId, Long problemId, AdminProblemUpdateRequest request) {
        AdminProblemDetailResponse current = getProblem(problemId);
        boolean choiceType = TYPE_CHOICE.equals(current.problemType());

        String questionText = current.questionText();
        if (request.questionText() != null) {
            if (!StringUtils.hasText(request.questionText())) {
                throw new BusinessException(ErrorCode.PROBLEM_TEXT_REQUIRED);
            }
            questionText = request.questionText();
        }

        String choices = current.choices();
        if (request.choices() != null) {
            boolean blank = !StringUtils.hasText(request.choices());
            if (choiceType && blank) {
                throw new BusinessException(ErrorCode.PROBLEM_CHOICES_REQUIRED);
            }
            if (!choiceType && !blank) {
                throw new BusinessException(ErrorCode.PROBLEM_CHOICES_NOT_ALLOWED);
            }
            choices = blank ? null : request.choices();
        }

        String answer = current.answer();
        if (request.answer() != null) {
            String trimmed = request.answer().strip();
            if (trimmed.isEmpty()) {
                throw new BusinessException(ErrorCode.PROBLEM_ANSWER_REQUIRED);
            }
            if (choiceType && !CHOICE_ANSWERS.contains(trimmed)) {
                throw new BusinessException(ErrorCode.PROBLEM_CHOICE_ANSWER_INVALID);
            }
            answer = trimmed;
        }

        String solution = current.solution();
        if (request.solution() != null) {
            solution = StringUtils.hasText(request.solution()) ? request.solution() : null;
        }

        List<String> changedFields = new ArrayList<>();
        if (!Objects.equals(questionText, current.questionText())) {
            changedFields.add("questionText");
        }
        if (!Objects.equals(choices, current.choices())) {
            changedFields.add("choices");
        }
        if (!Objects.equals(answer, current.answer())) {
            changedFields.add("answer");
        }
        if (!Objects.equals(solution, current.solution())) {
            changedFields.add("solution");
        }
        if (changedFields.isEmpty()) {
            throw new BusinessException(ErrorCode.PROBLEM_NO_CHANGES);
        }
        adminProblemMapper.updateContent(problemId, questionText, choices, answer, solution);
        adminAuditService.record(adminId, AdminActionType.PROBLEM_UPDATE, problemId, AdminAuditService.detail(
                "problemCode", current.problemCode(),
                "changedFields", changedFields,
                "answer", changedFields.contains("answer")
                        ? AdminAuditService.detail("before", current.answer(), "after", answer) : null));
        return getProblem(problemId);
    }

    /** 품질 지표: 정답률이 매우 낮은 문제 · 오류 신고가 많은 문제 (각 최대 20개) */
    public AdminProblemQualityResponse getQuality() {
        return new AdminProblemQualityResponse(QUALITY_MIN_ATTEMPTS, QUALITY_MAX_CORRECT_RATE,
                adminProblemMapper.findLowAccuracy(QUALITY_MIN_ATTEMPTS, QUALITY_MAX_CORRECT_RATE, QUALITY_LIMIT),
                adminProblemMapper.findMostReported(QUALITY_LIMIT));
    }

    /** 문제 오류 신고 목록. status 생략 시 전체, problemId 로 한 문제만 볼 수 있다. */
    public PageResponse<AdminProblemReportResponse> getReports(ReportStatus status, Long problemId, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String statusValue = status == null ? null : status.name();
        List<AdminProblemReportResponse> reports =
                adminProblemMapper.findReports(statusValue, problemId, safeSize, (long) safePage * safeSize);
        long total = adminProblemMapper.countReports(statusValue, problemId);
        return PageResponse.of(reports, safePage, safeSize, total);
    }

    /** 문제 오류 신고 처리 (RESOLVED | REJECTED). 없으면 404, 이미 처리됐으면 409 */
    @Transactional
    public AdminProblemReportResponse handleReport(Long adminId, Long problemReportId, String status) {
        AdminProblemReportResponse report = adminProblemMapper.findReportById(problemReportId);
        if (report == null) {
            throw new BusinessException(ErrorCode.PROBLEM_REPORT_NOT_FOUND);
        }
        int updated = adminProblemMapper.handleReport(problemReportId, status, adminId, LocalDateTime.now(clock));
        if (updated == 0) {
            throw new BusinessException(ErrorCode.PROBLEM_REPORT_ALREADY_HANDLED);
        }
        adminAuditService.record(adminId, ReportStatus.RESOLVED.name().equals(status)
                        ? AdminActionType.PROBLEM_REPORT_RESOLVE : AdminActionType.PROBLEM_REPORT_REJECT,
                problemReportId, AdminAuditService.detail("problemId", report.problemId()));
        return adminProblemMapper.findReportById(problemReportId);
    }

    private static String text(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private static String allowed(String value, Set<String> allowed) {
        String trimmed = text(value);
        if (trimmed != null && !allowed.contains(trimmed)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        return trimmed;
    }
}
