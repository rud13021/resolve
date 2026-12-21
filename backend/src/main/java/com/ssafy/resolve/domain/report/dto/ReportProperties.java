package com.ssafy.resolve.domain.report.dto;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * app.report.* 설정.
 * autoHideThreshold: 같은 대상에 대기 중 신고가 이 수 이상이면 자동으로 숨긴다. (0 이하면 자동 숨김을 하지 않는다)
 */
@ConfigurationProperties(prefix = "app.report")
public record ReportProperties(int autoHideThreshold) {
}
