package com.ssafy.resolve.global.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 현재 시각. KST(Asia/Seoul) 기준 Clock 을 제공해 테스트에서 시각을 고정할 수 있다. */
@Configuration
public class ClockConfig {

    public static final ZoneId KOREA_ZONE = ZoneId.of("Asia/Seoul");

    @Bean
    public Clock clock() {
        return Clock.system(KOREA_ZONE);
    }
}