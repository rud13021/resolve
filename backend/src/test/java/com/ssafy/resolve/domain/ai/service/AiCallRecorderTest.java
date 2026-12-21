package com.ssafy.resolve.domain.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.ai.dto.AiCallLog;
import com.ssafy.resolve.domain.ai.dto.AiCallType;
import com.ssafy.resolve.domain.ai.mapper.AiCallLogMapper;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

class AiCallRecorderTest {

    private static final long MS = 1_000_000L;

    private AiCallLogMapper mapper;
    private AtomicLong now;
    private AiCallRecorder recorder;

    @BeforeEach
    void setUp() {
        mapper = mock(AiCallLogMapper.class);
        now = new AtomicLong(0);
        recorder = new AiCallRecorder(mapper, now::get);
    }

    private AiCallLog recorded() {
        ArgumentCaptor<AiCallLog> captor = ArgumentCaptor.forClass(AiCallLog.class);
        verify(mapper).insert(captor.capture());
        return captor.getValue();
    }

    @Test
    void 성공하면_응답을_그대로_돌려주고_모델과_응답_시간을_남긴다() {
        String result = recorder.call(7L, AiCallType.RAG_TUTOR, () -> {
            now.addAndGet(1234 * MS);
            return "gms/gpt-5.4-mini";
        }, r -> r);

        assertThat(result).isEqualTo("gms/gpt-5.4-mini");
        assertThat(recorded()).isEqualTo(new AiCallLog(7L, "RAG_TUTOR", "gms/gpt-5.4-mini", true, 1234, null));
    }

    @Test
    void HTTP_오류는_상태_코드만_남기고_예외를_그대로_던진다() {
        HttpServerErrorException error = HttpServerErrorException.create(HttpStatus.SERVICE_UNAVAILABLE, "unavailable",
                HttpHeaders.EMPTY, "학생 질문이 담긴 본문".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);

        assertThatThrownBy(() -> recorder.call(7L, AiCallType.VISION_GRADING, () -> {
            now.addAndGet(50 * MS);
            throw error;
        }, r -> "x")).isSameAs(error);

        AiCallLog log = recorded();
        assertThat(log.success()).isFalse();
        assertThat(log.usedModel()).isNull();
        assertThat(log.latencyMs()).isEqualTo(50);
        assertThat(log.errorMessage()).isEqualTo("HTTP 503");
    }

    @Test
    void 연결_실패는_예외_종류만_남긴다() {
        ResourceAccessException error =
                new ResourceAccessException("I/O error on POST http://ai/...", new SocketTimeoutException("Read timed out"));

        assertThatThrownBy(() -> recorder.call(null, AiCallType.WEEKLY_REPORT, () -> {
            throw error;
        }, r -> "x")).isSameAs(error);

        assertThat(recorded().errorMessage())
                .isEqualTo("연결 실패: ResourceAccessException (SocketTimeoutException)");
    }

    @Test
    void 빈_응답은_실패로_남기고_null_을_돌려준다() {
        String result = recorder.<String>call(7L, AiCallType.RAG_TUTOR, () -> null, r -> "x");
        assertThat(result).isNull();

        AiCallLog log = recorded();
        assertThat(log.success()).isFalse();
        assertThat(log.errorMessage()).isEqualTo("빈 응답");
    }

    @Test
    void 기록에_실패해도_사용자_요청은_그대로_진행된다() {
        when(mapper.insert(any())).thenThrow(new IllegalStateException("DB down"));

        assertThat(recorder.call(7L, AiCallType.RAG_TUTOR, () -> "ok", r -> "gms/m")).isEqualTo("ok");
    }

    @Test
    void 긴_모델_이름은_칸_길이에_맞춰_자른다() {
        String longModel = "gms/" + "m".repeat(200);

        recorder.call(7L, AiCallType.RAG_TUTOR, () -> longModel, r -> r);

        assertThat(recorded().usedModel()).hasSize(100);
    }
}
