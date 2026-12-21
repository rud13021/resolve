package com.ssafy.resolve.domain.ai.service;

import com.ssafy.resolve.domain.ai.dto.AiCallLog;
import com.ssafy.resolve.domain.ai.dto.AiCallType;
import com.ssafy.resolve.domain.ai.mapper.AiCallLogMapper;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * FastAPI 호출 한 번을 감싸 응답 시간 · 성공 여부 · 사용 모델을 ai_call_log 에 남긴다. (관리자 AI 모니터링, F1328)
 * - 호출 결과(응답 또는 예외)는 그대로 돌려준다. 예외를 바꾸거나 삼키지 않는다.
 * - 기록에 실패해도 경고 로그만 남기고 사용자 요청은 그대로 진행한다.
 * - 응답이 null 이면 실패("빈 응답")로 기록한다. (호출한 쪽이 AI_SERVER_ERROR 로 바꾼다)
 */
@Slf4j
@Component
public class AiCallRecorder {

    static final int MAX_ERROR_LENGTH = 500;

    private final AiCallLogMapper aiCallLogMapper;
    private final LongSupplier nanoTime;

    @Autowired
    public AiCallRecorder(AiCallLogMapper aiCallLogMapper) {
        this(aiCallLogMapper, System::nanoTime);
    }

    AiCallRecorder(AiCallLogMapper aiCallLogMapper, LongSupplier nanoTime) {
        this.aiCallLogMapper = aiCallLogMapper;
        this.nanoTime = nanoTime;
    }

    public <T> T call(Long memberId, AiCallType type, Supplier<T> call, Function<T, String> usedModelOf) {
        long start = nanoTime.getAsLong();
        T response;
        try {
            response = call.get();
        } catch (RuntimeException e) {
            record(memberId, type, null, false, start, errorMessageOf(e));
            throw e;
        }
        if (response == null) {
            record(memberId, type, null, false, start, "빈 응답");
        } else {
            record(memberId, type, usedModelOf.apply(response), true, start, null);
        }
        return response;
    }

    private void record(Long memberId, AiCallType type, String usedModel, boolean success, long start,
                        String errorMessage) {
        long elapsedMs = (nanoTime.getAsLong() - start) / 1_000_000L;
        int latencyMs = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, elapsedMs));
        try {
            aiCallLogMapper.insert(new AiCallLog(memberId, type.name(), truncate(usedModel, 100), success,
                    latencyMs, truncate(errorMessage, MAX_ERROR_LENGTH)));
        } catch (RuntimeException e) {
            log.warn("AI 호출 기록 저장 실패 (type={}, success={}): {}", type, success, e.getClass().getSimpleName());
        }
    }

    /** HTTP 상태 · 예외 종류만 남긴다. (응답 본문 · 예외 메시지에는 요청 내용이 섞일 수 있어 담지 않는다) */
    static String errorMessageOf(RuntimeException e) {
        if (e instanceof RestClientResponseException responseException) {
            return "HTTP " + responseException.getStatusCode().value();
        }
        String name = e.getClass().getSimpleName();
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String rootName = root == e ? null : root.getClass().getSimpleName();
        String prefix = e instanceof RestClientException ? "연결 실패: " : "오류: ";
        return prefix + name + (rootName != null && !rootName.equals(name) ? " (" + rootName + ")" : "");
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
