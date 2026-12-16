package com.ssafy.resolve.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** @Scheduled 작업을 켠다. (커뮤니티 이미지 정리 — CommunityImageCleanupJob) */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
