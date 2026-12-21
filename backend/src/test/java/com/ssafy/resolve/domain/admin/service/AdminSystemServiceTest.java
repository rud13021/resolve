package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.admin.dto.AdminHealthComponent;
import com.ssafy.resolve.domain.admin.dto.AdminSystemHealthResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminSystemMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.CannotGetJdbcConnectionException;

class AdminSystemServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);

    @Test
    void 서버_DB_AI_순서로_상태를_돌려주고_DB_가_안_되면_예외_종류만_담는다() {
        AdminSystemMapper mapper = mock(AdminSystemMapper.class);
        AiServerHealthProbe probe = mock(AiServerHealthProbe.class);
        when(mapper.ping()).thenThrow(new CannotGetJdbcConnectionException("jdbc:mysql://secret-host password=xx"));
        when(probe.probe()).thenReturn(AdminHealthComponent.up("AI_SERVER", 12L, "0.2.3"));
        long startedMillis = NOW.minusHours(2).atZone(ZONE).toInstant().toEpochMilli();
        AdminSystemService service = new AdminSystemService(mapper, probe,
                Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE), () -> startedMillis);

        AdminSystemHealthResponse health = service.getHealth();

        assertThat(health.uptimeSeconds()).isEqualTo(7200);
        assertThat(health.serverStartedAt()).isEqualTo(NOW.minusHours(2));
        assertThat(health.components()).extracting(AdminHealthComponent::name)
                .containsExactly("SERVER", "DATABASE", "AI_SERVER");
        AdminHealthComponent db = health.components().get(1);
        assertThat(db.status()).isEqualTo("DOWN");
        assertThat(db.message()).isEqualTo("연결 실패: CannotGetJdbcConnectionException").doesNotContain("secret");
        assertThat(health.components().get(2).version()).isEqualTo("0.2.3");
    }
}
