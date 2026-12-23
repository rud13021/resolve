package com.ssafy.resolve.domain.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.resolve.domain.ai.dto.AiCallType;
import com.ssafy.resolve.domain.ai.dto.AiCoachingLog;
import com.ssafy.resolve.domain.ai.dto.AiCoachingLogRow;
import com.ssafy.resolve.domain.ai.dto.AiTutorRequest;
import com.ssafy.resolve.domain.ai.dto.AiTutorResponse;
import com.ssafy.resolve.domain.ai.dto.FastApiDtos;
import com.ssafy.resolve.domain.ai.mapper.AiMapper;
import com.ssafy.resolve.domain.payment.service.PaymentService;
import com.ssafy.resolve.domain.problem.dto.ProblemDetailResponse;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import com.ssafy.resolve.domain.study.mapper.WrongNoteMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class AiServiceTest {

    @Mock
    private RestClient aiServerRestClient;
    @Mock
    private AiMapper aiMapper;
    @Mock
    private ProblemMapper problemMapper;
    @Mock
    private WrongNoteMapper wrongNoteMapper;
    @Mock
    private PaymentService paymentService;
    @Mock
    private AiCallRecorder aiCallRecorder;

    private AiService aiService;

    @BeforeEach
    void setUp() {
        aiService = new AiService(
                aiServerRestClient,
                aiMapper,
                problemMapper,
                wrongNoteMapper,
                new ObjectMapper(),
                paymentService,
                aiCallRecorder
        );
    }

    @Test
    @DisplayName("AI 튜터: 정상 응답 시 코칭 로그를 저장하고 선차감 쿼터를 환불하지 않는다")
    void diagnoseWithTutor_success_savesLogWithoutRelease() {
        when(problemMapper.findById(10L)).thenReturn(mock(ProblemDetailResponse.class));
        when(paymentService.reserveAiQuota(1L)).thenReturn(null);

        FastApiDtos.TutorResponse fastApiRes = mock(FastApiDtos.TutorResponse.class);
        when(fastApiRes.usedModel()).thenReturn("gms/gpt-5.4-mini");
        when(fastApiRes.tracedConceptIds()).thenReturn(List.of(100, 50));
        when(fastApiRes.prerequisiteTree()).thenReturn(List.of());
        when(fastApiRes.aiFeedback()).thenReturn("단계별 풀이");
        when(aiCallRecorder.call(eq(1L), eq(AiCallType.RAG_TUTOR), any(), any())).thenReturn(fastApiRes);

        AiTutorRequest req = mock(AiTutorRequest.class);
        when(req.problemId()).thenReturn(10L);
        when(req.detailId()).thenReturn(null);
        when(req.submittedAnswer()).thenReturn("①");
        when(req.studentQuestion()).thenReturn("왜 틀렸나요?");

        AiTutorResponse res = aiService.diagnoseWithTutor(1L, req);

        assertThat(res.usedModel()).isEqualTo("gms/gpt-5.4-mini");
        assertThat(res.aiFeedback()).isEqualTo("단계별 풀이");
        verify(aiMapper).insertCoachingLog(any(AiCoachingLog.class));
        verify(paymentService, never()).releaseAiQuota(any(), any());
    }

    @Test
    @DisplayName("AI 튜터: FastAPI 통신 실패 시 AI_SERVER_ERROR를 던지고 선차감 쿼터를 환불한다")
    void diagnoseWithTutor_fastApiError_releasesReservedQuota() {
        when(problemMapper.findById(10L)).thenReturn(mock(ProblemDetailResponse.class));
        when(paymentService.reserveAiQuota(1L)).thenReturn(null);
        when(aiCallRecorder.call(eq(1L), eq(AiCallType.RAG_TUTOR), any(), any()))
                .thenThrow(new ResourceAccessException("timeout"));

        AiTutorRequest req = mock(AiTutorRequest.class);
        when(req.problemId()).thenReturn(10L);
        when(req.detailId()).thenReturn(null);

        assertThatThrownBy(() -> aiService.diagnoseWithTutor(1L, req))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.AI_SERVER_ERROR);

        verify(paymentService).releaseAiQuota(1L, null);
        verify(aiMapper, never()).insertCoachingLog(any());
    }

    @Test
    @DisplayName("AI 튜터: 코칭 로그 DB 저장 실패 시에도 선차감 쿼터를 환불한다")
    void diagnoseWithTutor_dbSaveError_releasesReservedQuota() {
        when(problemMapper.findById(10L)).thenReturn(mock(ProblemDetailResponse.class));
        when(paymentService.reserveAiQuota(1L)).thenReturn(null);

        FastApiDtos.TutorResponse fastApiRes = mock(FastApiDtos.TutorResponse.class);
        when(fastApiRes.tracedConceptIds()).thenReturn(List.of(100));
        when(fastApiRes.aiFeedback()).thenReturn("풀이");
        when(aiCallRecorder.call(eq(1L), eq(AiCallType.RAG_TUTOR), any(), any())).thenReturn(fastApiRes);
        doThrow(new RuntimeException("db error")).when(aiMapper).insertCoachingLog(any(AiCoachingLog.class));

        AiTutorRequest req = mock(AiTutorRequest.class);
        when(req.problemId()).thenReturn(10L);
        when(req.detailId()).thenReturn(null);

        assertThatThrownBy(() -> aiService.diagnoseWithTutor(1L, req))
                .isInstanceOf(RuntimeException.class);

        verify(paymentService).releaseAiQuota(1L, null);
    }

    @Test
    @DisplayName("Vision 채점: 빈 이미지 파일이면 쿼터를 차감하지 않고 INVALID_IMAGE_FILE 예외를 던진다")
    void gradeHandwriting_emptyImage_throwsWithoutReservingQuota() {
        when(problemMapper.findById(10L)).thenReturn(mock(ProblemDetailResponse.class));
        MultipartFile emptyFile = mock(MultipartFile.class);
        when(emptyFile.isEmpty()).thenReturn(true);

        assertThatThrownBy(() -> aiService.gradeHandwriting(1L, 10L, null, null, emptyFile))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_IMAGE_FILE);

        verify(paymentService, never()).reserveAiQuota(any());
    }

    @Test
    @DisplayName("코칭 이력 상세 조회: 다른 회원의 이력을 조회하면 FORBIDDEN 예외를 던진다")
    void getCoachingLogDetail_otherMember_throwsForbidden() {
        AiCoachingLogRow row = mock(AiCoachingLogRow.class);
        when(row.getMemberId()).thenReturn(2L);
        when(aiMapper.findCoachingLogById(99L)).thenReturn(row);

        assertThatThrownBy(() -> aiService.getCoachingLogDetail(1L, 99L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
    }
}