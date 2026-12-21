package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminHealthComponent;
import com.ssafy.resolve.domain.admin.dto.AdminSystemHealthResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminSystemMapper;
import java.lang.management.ManagementFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 시스템 상태 (F1336): Spring Boot 서버 · DB 연결 · AI 서버(FastAPI /health).
 * 트랜잭션을 열지 않는다. (DB 가 안 될 때도 DOWN 으로 답하려고)
 */
@Service
public class AdminSystemService {

    private final AdminSystemMapper adminSystemMapper;
    private final AiServerHealthProbe aiServerHealthProbe;
    private final Clock clock;
    private final LongSupplier serverStartMillis;

    @Autowired
    public AdminSystemService(AdminSystemMapper adminSystemMapper, AiServerHealthProbe aiServerHealthProbe, Clock clock) {
        this(adminSystemMapper, aiServerHealthProbe, clock, () -> ManagementFactory.getRuntimeMXBean().getStartTime());
    }

    /** 테스트용: 서버 시작 시각을 정해 넣는다 */
    AdminSystemService(AdminSystemMapper adminSystemMapper, AiServerHealthProbe aiServerHealthProbe, Clock clock,
                       LongSupplier serverStartMillis) {
        this.adminSystemMapper = adminSystemMapper;
        this.aiServerHealthProbe = aiServerHealthProbe;
        this.clock = clock;
        this.serverStartMillis = serverStartMillis;
    }

    public AdminSystemHealthResponse getHealth() {
        Instant startedAt = Instant.ofEpochMilli(serverStartMillis.getAsLong());
        Instant now = clock.instant();
        AdminHealthComponent server = AdminHealthComponent.up("SERVER", null, "Java " + Runtime.version().feature());
        return new AdminSystemHealthResponse(
                LocalDateTime.ofInstant(now, clock.getZone()).truncatedTo(ChronoUnit.SECONDS),
                LocalDateTime.ofInstant(startedAt, clock.getZone()).truncatedTo(ChronoUnit.SECONDS),
                Math.max(0, Duration.between(startedAt, now).toSeconds()),
                List.of(server, database(), aiServerHealthProbe.probe()));
    }

    private AdminHealthComponent database() {
        long start = System.nanoTime();
        try {
            adminSystemMapper.ping();
            return AdminHealthComponent.up("DATABASE", (System.nanoTime() - start) / 1_000_000, null);
        } catch (RuntimeException e) {
            return AdminHealthComponent.down("DATABASE", (System.nanoTime() - start) / 1_000_000,
                    "연결 실패: " + e.getClass().getSimpleName());
        }
    }
}
