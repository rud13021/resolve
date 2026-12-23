package com.ssafy.resolve.domain.payment.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import com.ssafy.resolve.global.config.ExternalHttp;
import java.time.Duration;

@Slf4j
@Component
public class TossPaymentsClient {

    private static final String TOSS_API_BASE = "https://api.tosspayments.com";
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String secretKey;

    public TossPaymentsClient(
            ObjectMapper objectMapper,
            @Value("${app.toss.secret-key:}") String secretKey
    ) {
        this.restClient = RestClient.builder()
                .baseUrl(TOSS_API_BASE)
                .requestFactory(ExternalHttp.requestFactory(Duration.ofSeconds(3), Duration.ofSeconds(60)))
                .build();
        this.objectMapper = objectMapper;
        this.secretKey = secretKey != null ? secretKey.trim() : "";
    }

    public boolean isConfigured() {
        return StringUtils.hasText(secretKey);
    }

    public String getSecretKeyForCustomerHash() {
        return secretKey;
    }

    public TossConfirmResult confirmPayment(String paymentKey, String orderId, int amount) {
        ensureConfigured();
        try {
            String rawBody = restClient.post()
                    .uri("/v1/payments/confirm")
                    .header(HttpHeaders.AUTHORIZATION, buildBasicAuthHeader())
                    .header("Idempotency-Key", orderId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "paymentKey", paymentKey,
                            "orderId", orderId,
                            "amount", amount
                    ))
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(rawBody);
            String method = textOrNull(root.get("method"));
            String receiptUrl = root.has("receipt") ? textOrNull(root.get("receipt").get("url")) : null;
            LocalDateTime approvedAt = parseKstDateTime(textOrNull(root.get("approvedAt")));
            return new TossConfirmResult(method, receiptUrl, approvedAt);
        } catch (RestClientResponseException e) {
            // 같은 Idempotency-Key 의 첫 요청을 토스가 아직 처리 중이면 거절이 아니다.
            if (e.getStatusCode().value() == 409) {
                log.warn("토스페이먼츠 승인 처리 중 (orderId={})", orderId);
                throw new BusinessException(ErrorCode.PAYMENT_RESULT_UNKNOWN);
            }
            String tossMsg = extractTossErrorMessage(e.getResponseBodyAsString());
            log.error("토스페이먼츠 결제 승인 실패 (status={}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            if (StringUtils.hasText(tossMsg)) {
                throw new BusinessException(ErrorCode.PAYMENT_CONFIRM_FAILED, tossMsg);
            }
            throw new BusinessException(ErrorCode.PAYMENT_CONFIRM_FAILED);
        } catch (RestClientException | com.fasterxml.jackson.core.JsonProcessingException e) {
            log.error("토스페이먼츠 승인 통신 오류", e);
            throw new BusinessException(ErrorCode.PAYMENT_RESULT_UNKNOWN);
        }
    }

    public void cancelPayment(String paymentKey, String cancelReason, String idempotencyKey) {
        ensureConfigured();
        try {
            restClient.post()
                    .uri("/v1/payments/{paymentKey}/cancel", paymentKey)
                    .header(HttpHeaders.AUTHORIZATION, buildBasicAuthHeader())
                    .header("Idempotency-Key", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("cancelReason", cancelReason))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            String tossMsg = extractTossErrorMessage(e.getResponseBodyAsString());
            log.error("토스페이먼츠 결제 취소 실패 (status={}): {}", e.getStatusCode(), e.getResponseBodyAsString());
            if (StringUtils.hasText(tossMsg)) {
                throw new BusinessException(ErrorCode.PAYMENT_CANCEL_FAILED, tossMsg);
            }
            throw new BusinessException(ErrorCode.PAYMENT_CANCEL_FAILED);
        } catch (RestClientException e) {
            log.error("토스페이먼츠 취소 통신 오류", e);
            throw new BusinessException(ErrorCode.PAYMENT_CANCEL_FAILED);
        }
    }

    private void ensureConfigured() {
        if (!isConfigured()) {
            throw new BusinessException(ErrorCode.PAYMENT_NOT_CONFIGURED);
        }
    }

    private String buildBasicAuthHeader() {
        String encoded = Base64.getEncoder()
                .encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8));
        return "Basic " + encoded;
    }

    private String extractTossErrorMessage(String body) {
        if (!StringUtils.hasText(body)) return null;
        try {
            JsonNode node = objectMapper.readTree(body);
            return textOrNull(node.get("message"));
        } catch (Exception ignored) {
            return null;
        }
    }

    private String textOrNull(JsonNode node) {
        return (node != null && !node.isNull() && StringUtils.hasText(node.asText()))
                ? node.asText() : null;
    }

    private LocalDateTime parseKstDateTime(String isoOffset) {
        if (!StringUtils.hasText(isoOffset)) {
            return LocalDateTime.now(KST);
        }
        try {
            return OffsetDateTime.parse(isoOffset).atZoneSameInstant(KST).toLocalDateTime();
        } catch (Exception ignored) {
            return LocalDateTime.now(KST);
        }
    }

    public record TossConfirmResult(
            String method,
            String receiptUrl,
            LocalDateTime approvedAt
    ) {
    }
}