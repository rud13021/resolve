package com.ssafy.resolve.domain.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.resolve.domain.ai.dto.AiCallType;
import com.ssafy.resolve.domain.ai.dto.AiCoachingLog;
import com.ssafy.resolve.domain.ai.dto.AiCoachingLogResponse;
import com.ssafy.resolve.domain.ai.dto.AiCoachingLogRow;
import com.ssafy.resolve.domain.ai.dto.AiTutorRequest;
import com.ssafy.resolve.domain.ai.dto.AiTutorResponse;
import com.ssafy.resolve.domain.ai.dto.AiVisionGradeResponse;
import com.ssafy.resolve.domain.ai.dto.AiWeeklyReport;
import com.ssafy.resolve.domain.ai.dto.AiWeeklyReportResponse;
import com.ssafy.resolve.domain.ai.dto.AiWeeklyReportRow;
import com.ssafy.resolve.domain.ai.dto.FastApiDtos;
import com.ssafy.resolve.domain.ai.mapper.AiMapper;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import com.ssafy.resolve.domain.study.dto.StudyLogDetail;
import com.ssafy.resolve.domain.study.mapper.WrongNoteMapper;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import com.ssafy.resolve.domain.payment.service.PaymentService;
import com.ssafy.resolve.domain.payment.dto.AiQuotaReservation;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiService {

    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp"
    );

    private final RestClient aiServerRestClient;
    private final AiMapper aiMapper;
    private final ProblemMapper problemMapper;
    private final WrongNoteMapper wrongNoteMapper;
    private final ObjectMapper objectMapper;
    private final PaymentService paymentService;
    private final AiCallRecorder aiCallRecorder;

    private <T> T withAiQuota(Long memberId, Supplier<T> work) {
        AiQuotaReservation reservation = paymentService.reserveAiQuota(memberId);
        try {
            return work.get();
        } catch (RuntimeException e) {
            paymentService.releaseAiQuota(memberId, reservation);
            throw e;
        }
    }

    /**
     * 1. 선수 개념 역추적 RAG 튜터 진단 호출 및 로그 저장
     */
    public AiTutorResponse diagnoseWithTutor(Long memberId, AiTutorRequest request) {
        ensureProblemExists(request.problemId());
        Long validDetailId = validateOptionalDetailId(memberId, request.detailId());

        Map<String, Object> payload = new HashMap<>();
        payload.put("problem_id", request.problemId());
        payload.put("submitted_answer", cleanOptionalString(request.submittedAnswer()));
        payload.put("student_question", cleanOptionalString(request.studentQuestion()));

        return withAiQuota(memberId, () -> {
            FastApiDtos.TutorResponse aiRes = callTutorEndpoint(memberId, payload);

            List<Integer> tracedIds = aiRes.tracedConceptIds() != null ? aiRes.tracedConceptIds() : List.of();
            AiCoachingLog logEntity = AiCoachingLog.builder()
                    .memberId(memberId)
                    .detailId(validDetailId)
                    .problemId(request.problemId())
                    .coachingType("RAG_TUTOR")
                    .tracedConceptIds(toJsonString(tracedIds))
                    .aiFeedback(aiRes.aiFeedback())
                    .build();
            aiMapper.insertCoachingLog(logEntity);

            return new AiTutorResponse(
                    logEntity.getCoachingId(),
                    request.problemId(),
                    validDetailId,
                    aiRes.usedModel(),
                    tracedIds,
                    aiRes.prerequisiteTree() != null ? aiRes.prerequisiteTree() : List.of(),
                    aiRes.aiFeedback(),
                    LocalDateTime.now()
            );
        });
    }

    /**
     * 2. 손글씨 풀이 노트 Vision 채점 호출 및 로그 저장
     */
    public AiVisionGradeResponse gradeHandwriting(
            Long memberId, Long problemId, Long detailId, String submittedAnswer, MultipartFile image) {
        ensureProblemExists(problemId);
        Long validDetailId = validateOptionalDetailId(memberId, detailId);

        if (image == null || image.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
        }
        if (image.getSize() > MAX_IMAGE_BYTES) {
            throw new BusinessException(ErrorCode.PAYLOAD_TOO_LARGE);
        }
        String contentType = image.getContentType();
        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase())) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
        }

        byte[] imageBytes;
        try {
            imageBytes = image.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
        }

        String originalFilename = (image.getOriginalFilename() != null && !image.getOriginalFilename().isBlank())
                ? image.getOriginalFilename()
                : "handwriting.jpg";

        MultiValueMap<String, Object> multipartBody = new LinkedMultiValueMap<>();
        multipartBody.add("problem_id", String.valueOf(problemId));
        String cleanedAnswer = cleanOptionalString(submittedAnswer);
        if (cleanedAnswer != null) {
            multipartBody.add("submitted_answer", cleanedAnswer);
        }

        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.parseMediaType(contentType));
        ByteArrayResource fileResource = new ByteArrayResource(imageBytes) {
            @Override
            public String getFilename() {
                return originalFilename;
            }
        };
        multipartBody.add("image", new HttpEntity<>(fileResource, fileHeaders));

        return withAiQuota(memberId, () -> {
            FastApiDtos.VisionResponse aiRes = callVisionEndpoint(memberId, multipartBody);

            List<Integer> tracedIds = aiRes.tracedConceptIds() != null ? aiRes.tracedConceptIds() : List.of();
            AiCoachingLog logEntity = AiCoachingLog.builder()
                    .memberId(memberId)
                    .detailId(validDetailId)
                    .problemId(problemId)
                    .coachingType("VISION_GRADING")
                    .handwritingImageUrl(null)
                    .ocrExtractedText(aiRes.ocrExtractedText())
                    .tracedConceptIds(toJsonString(tracedIds))
                    .aiFeedback(aiRes.aiFeedback())
                    .partialScore(aiRes.partialScore())
                    .build();
            aiMapper.insertCoachingLog(logEntity);

            return new AiVisionGradeResponse(
                    logEntity.getCoachingId(),
                    problemId,
                    validDetailId,
                    aiRes.usedModel(),
                    tracedIds,
                    aiRes.ocrExtractedText(),
                    aiRes.isCorrect(),
                    aiRes.partialScore(),
                    aiRes.errorStep(),
                    aiRes.aiFeedback(),
                    LocalDateTime.now()
            );
        });
    }

    /**
     * 3. AI 주간 메타인지 리포트 생성 및 저장 (동일 주간은 최신본으로 갱신)
     */
    public AiWeeklyReportResponse generateWeeklyReport(Long memberId, int days) {
        Map<String, Object> payload = Map.of(
                "member_id", memberId,
                "days", days
        );

        return withAiQuota(memberId, () -> {
            FastApiDtos.WeeklyReportResponse aiRes = callWeeklyReportEndpoint(memberId, payload);

            LocalDate weekStart = LocalDate.parse(aiRes.weekStartDate());
            LocalDate weekEnd = LocalDate.parse(aiRes.weekEndDate());

            AiWeeklyReport entity = AiWeeklyReport.builder()
                    .memberId(memberId)
                    .weekStartDate(weekStart)
                    .weekEndDate(weekEnd)
                    .weakCategory(aiRes.weakCategory())
                    .rootConceptId(aiRes.rootConceptId())
                    .summaryJson(toJsonString(aiRes.summaryJson()))
                    .aiReportContent(aiRes.aiReportContent())
                    .build();
            aiMapper.upsertWeeklyReport(entity);

            AiWeeklyReportRow saved = aiMapper.findWeeklyReportByMemberAndStartDate(memberId, weekStart);
            return toWeeklyReportResponse(saved, aiRes.usedModel());
        });
    }

    public PageResponse<AiCoachingLogResponse> getCoachingLogs(
            Long memberId, Long problemId, String coachingType, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        List<AiCoachingLogResponse> content = aiMapper
                .findCoachingLogs(memberId, problemId, coachingType, safeSize, safePage * safeSize)
                .stream()
                .map(this::toCoachingLogResponse)
                .toList();
        long total = aiMapper.countCoachingLogs(memberId, problemId, coachingType);
        return PageResponse.of(content, safePage, safeSize, total);
    }

    public AiCoachingLogResponse getCoachingLogDetail(Long memberId, Long coachingId) {
        AiCoachingLogRow row = aiMapper.findCoachingLogById(coachingId);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        if (!row.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return toCoachingLogResponse(row);
    }

    public List<AiWeeklyReportResponse> getWeeklyReports(Long memberId) {
        return aiMapper.findWeeklyReportsByMember(memberId).stream()
                .map(row -> toWeeklyReportResponse(row, null))
                .toList();
    }

    public AiWeeklyReportResponse getWeeklyReportDetail(Long memberId, Long reportId) {
        AiWeeklyReportRow row = aiMapper.findWeeklyReportById(reportId);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        if (!row.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return toWeeklyReportResponse(row, null);
    }

    private FastApiDtos.TutorResponse callTutorEndpoint(Long memberId, Map<String, Object> payload) {
        try {
            FastApiDtos.TutorResponse response = aiCallRecorder.call(memberId, AiCallType.RAG_TUTOR,
                    () -> aiServerRestClient.post()
                            .uri("/api/ai/tutor/diagnose")
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(payload)
                            .retrieve()
                            .body(FastApiDtos.TutorResponse.class),
                    FastApiDtos.TutorResponse::usedModel);
            if (response == null) {
                throw new BusinessException(ErrorCode.AI_SERVER_ERROR);
            }
            return response;
        } catch (RestClientResponseException e) {
            log.error("FastAPI RAG 튜터 오류 (status={}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            if (e.getStatusCode().value() == 404) {
                throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
            }
            throw new BusinessException(ErrorCode.AI_SERVER_ERROR);
        } catch (RestClientException e) {
            log.error("FastAPI RAG 튜터 연결 실패", e);
            throw new BusinessException(ErrorCode.AI_SERVER_ERROR);
        }
    }

    private FastApiDtos.VisionResponse callVisionEndpoint(Long memberId, MultiValueMap<String, Object> multipartBody) {
        try {
            FastApiDtos.VisionResponse response = aiCallRecorder.call(memberId, AiCallType.VISION_GRADING,
                    () -> aiServerRestClient.post()
                            .uri("/api/ai/vision/grade")
                            .contentType(MediaType.MULTIPART_FORM_DATA)
                            .body(multipartBody)
                            .retrieve()
                            .body(FastApiDtos.VisionResponse.class),
                    FastApiDtos.VisionResponse::usedModel);
            if (response == null) {
                throw new BusinessException(ErrorCode.AI_SERVER_ERROR);
            }
            return response;
        } catch (RestClientResponseException e) {
            log.error("FastAPI Vision 채점 오류 (status={}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            if (e.getStatusCode().value() == 400) {
                throw new BusinessException(ErrorCode.INVALID_IMAGE_FILE);
            }
            if (e.getStatusCode().value() == 404) {
                throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
            }
            throw new BusinessException(ErrorCode.AI_SERVER_ERROR);
        } catch (RestClientException e) {
            log.error("FastAPI Vision 채점 연결 실패", e);
            throw new BusinessException(ErrorCode.AI_SERVER_ERROR);
        }
    }

    private FastApiDtos.WeeklyReportResponse callWeeklyReportEndpoint(Long memberId, Map<String, Object> payload) {
        try {
            FastApiDtos.WeeklyReportResponse response = aiCallRecorder.call(memberId, AiCallType.WEEKLY_REPORT,
                    () -> aiServerRestClient.post()
                            .uri("/api/ai/report/weekly")
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(payload)
                            .retrieve()
                            .body(FastApiDtos.WeeklyReportResponse.class),
                    FastApiDtos.WeeklyReportResponse::usedModel);
            if (response == null) {
                throw new BusinessException(ErrorCode.AI_SERVER_ERROR);
            }
            return response;
        } catch (RestClientResponseException e) {
            log.error("FastAPI 주간 리포트 오류 (status={}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            if (e.getStatusCode().value() == 400) {
                throw new BusinessException(ErrorCode.AI_REPORT_NO_STUDY_DATA);
            }
            if (e.getStatusCode().value() == 404) {
                throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
            }
            throw new BusinessException(ErrorCode.AI_SERVER_ERROR);
        } catch (RestClientException e) {
            log.error("FastAPI 주간 리포트 연결 실패", e);
            throw new BusinessException(ErrorCode.AI_SERVER_ERROR);
        }
    }

    private void ensureProblemExists(Long problemId) {
        if (problemMapper.findById(problemId) == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
    }

    private Long validateOptionalDetailId(Long memberId, Long detailId) {
        if (detailId == null || detailId <= 0) {
            return null;
        }
        StudyLogDetail detail = wrongNoteMapper.findDetailById(detailId);
        if (detail == null) {
            throw new BusinessException(ErrorCode.STUDY_LOG_NOT_FOUND);
        }
        if (!detail.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return detailId;
    }

    private String cleanOptionalString(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return (trimmed.isEmpty() || trimmed.equalsIgnoreCase("string") || trimmed.equalsIgnoreCase("null"))
                ? null : trimmed;
    }

    private String toJsonString(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            log.warn("JSON 직렬화 실패", e);
            return null;
        }
    }

    private List<Integer> parseIntList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Integer>>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private JsonNode parseJsonNode(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private AiCoachingLogResponse toCoachingLogResponse(AiCoachingLogRow row) {
        return new AiCoachingLogResponse(
                row.getCoachingId(),
                row.getDetailId(),
                row.getProblemId(),
                row.getProblemCode(),
                row.getSchool(),
                row.getGrade(),
                row.getCategory(),
                row.getConceptId(),
                row.getConceptName(),
                row.getCoachingType(),
                row.getHandwritingImageUrl(),
                row.getOcrExtractedText(),
                parseIntList(row.getTracedConceptIds()),
                row.getAiFeedback(),
                row.getPartialScore(),
                row.getCreatedAt()
        );
    }

    private AiWeeklyReportResponse toWeeklyReportResponse(AiWeeklyReportRow row, String usedModel) {
        return new AiWeeklyReportResponse(
                row.getReportId(),
                row.getWeekStartDate(),
                row.getWeekEndDate(),
                row.getWeakCategory(),
                row.getRootConceptId(),
                row.getRootConceptName(),
                row.getRootConceptSemester(),
                parseJsonNode(row.getSummaryJson()),
                row.getAiReportContent(),
                usedModel,
                row.getCreatedAt()
        );
    }
}