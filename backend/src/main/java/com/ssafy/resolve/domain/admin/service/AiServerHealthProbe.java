package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminHealthComponent;
import com.ssafy.resolve.global.config.AiServerProperties;
import java.time.Duration;
import java.util.Map;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * FastAPI GET /health 확인. AI 호출용 RestClient(읽기 60초)와 따로 짧은 제한 시간(2초)을 쓴다.
 * AI 호출 기록(ai_call_log)에는 남기지 않는다. 실패 메시지에는 상태 · 예외 종류만 담는다.
 */
@Component
public class AiServerHealthProbe {

    static final Duration TIMEOUT = Duration.ofSeconds(2);

    private final RestClient restClient;

    public AiServerHealthProbe(AiServerProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT);
        factory.setReadTimeout(TIMEOUT);
        this.restClient = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(factory).build();
    }

    public AdminHealthComponent probe() {
        long start = System.nanoTime();
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = restClient.get().uri("/health").retrieve().body(Map.class);
            long latency = elapsedMs(start);
            Object status = body == null ? null : body.get("status");
            if (!"ok".equals(status)) {
                return AdminHealthComponent.down("AI_SERVER", latency, "상태: " + status);
            }
            Object version = body.get("version");
            return AdminHealthComponent.up("AI_SERVER", latency, version == null ? null : version.toString());
        } catch (RestClientResponseException e) {
            return AdminHealthComponent.down("AI_SERVER", elapsedMs(start), "HTTP " + e.getStatusCode().value());
        } catch (RuntimeException e) {
            return AdminHealthComponent.down("AI_SERVER", elapsedMs(start), "연결 실패: " + e.getClass().getSimpleName());
        }
    }

    private static long elapsedMs(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
