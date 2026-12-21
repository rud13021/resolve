package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.admin.dto.AdminMembershipResponse;
import com.ssafy.resolve.domain.admin.dto.AdminMembershipRow;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentDailyRow;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentSummaryResponse;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentTotal;
import com.ssafy.resolve.domain.admin.dto.AdminPlanRevenue;
import com.ssafy.resolve.domain.admin.dto.AdminPlanRevenueRow;
import com.ssafy.resolve.domain.admin.mapper.AdminPaymentMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AdminPaymentServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private static final LocalDateTime NOW = TODAY.atTime(10, 0);

    private AdminPaymentMapper mapper;
    private AdminPaymentService service;

    @BeforeEach
    void setUp() {
        mapper = mock(AdminPaymentMapper.class);
        service = new AdminPaymentService(mapper, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        when(mapper.sumPaid(any(), any())).thenReturn(new AdminPaymentTotal(0, 0));
        when(mapper.sumCanceled(any(), any())).thenReturn(new AdminPaymentTotal(0, 0));
        when(mapper.sumPaidByMember(any())).thenReturn(new AdminPaymentTotal(0, 0));
    }

    private static String fieldOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            return e.getField();
        }
        throw new AssertionError("예외가 나지 않았습니다");
    }

    @Test
    void 잘못된_상태_상품_기간은_400() {
        assertThat(fieldOf(() -> service.getPayments("PAID", null, null, null, null, null, 0, 20))).isEqualTo("status");
        assertThat(fieldOf(() -> service.getPayments(null, "PRO_1D", null, null, null, null, 0, 20)))
                .isEqualTo("planCode");
        assertThat(fieldOf(() -> service.getPayments(null, null, null, null, TODAY, TODAY.minusDays(1), 0, 20)))
                .isEqualTo("from");
        verifyNoInteractions(mapper);
    }

    @Test
    void 목록_기간은_주문일_to_다음날_0시까지_크기는_100까지() {
        service.getPayments("done", "pro_30d", null, " a@b.c ", TODAY.minusDays(6), TODAY, 2, 500);
        ArgumentCaptor<AdminPaymentSearchCondition> captor = ArgumentCaptor.forClass(AdminPaymentSearchCondition.class);
        verify(mapper).findAll(captor.capture());
        AdminPaymentSearchCondition c = captor.getValue();
        assertThat(c.status()).isEqualTo("DONE");
        assertThat(c.planCode()).isEqualTo("PRO_30D");
        assertThat(c.keyword()).isEqualTo("a@b.c");
        assertThat(c.from()).isEqualTo(TODAY.minusDays(6).atStartOfDay());
        assertThat(c.to()).isEqualTo(TODAY.plusDays(1).atStartOfDay());
        assertThat(c.size()).isEqualTo(100);
        assertThat(c.offset()).isEqualTo(200);
    }

    @Test
    void 집계는_빈_날을_0으로_채우고_상품_이름을_붙인다() {
        when(mapper.sumPaid(any(), any())).thenReturn(new AdminPaymentTotal(13800, 2));
        when(mapper.dailyPaid(any(), any())).thenReturn(List.of(new AdminPaymentDailyRow(TODAY, 13800, 2)));
        when(mapper.dailyCanceled(any(), any())).thenReturn(List.of(new AdminPaymentDailyRow(TODAY.minusDays(1), 4900, 1)));
        when(mapper.revenueByPlan(any(), any())).thenReturn(List.of(new AdminPlanRevenueRow("PRO_30D", 2, 13800),
                new AdminPlanRevenueRow("OLD_PLAN", 1, 100)));
        when(mapper.countProActive(NOW)).thenReturn(3L);

        AdminPaymentSummaryResponse summary = service.getSummary(7);

        assertThat(summary.revenue()).isEqualTo(13800);
        assertThat(summary.proActiveMembers()).isEqualTo(3);
        assertThat(summary.daily()).hasSize(7);
        assertThat(summary.daily().get(6).revenue()).isEqualTo(13800);
        assertThat(summary.daily().get(5).canceledAmount()).isEqualTo(4900);
        assertThat(summary.daily().get(0).date()).isEqualTo(TODAY.minusDays(6));
        // 지금 판매하지 않는 상품 코드도 매출에서 빠지지 않는다 (이름만 비어 있다)
        assertThat(summary.byPlan()).extracting(AdminPlanRevenue::planCode).containsExactly("PRO_30D", "OLD_PLAN");
        assertThat(summary.byPlan().get(0).planName()).isNotBlank();
        assertThat(summary.byPlan().get(1).planName()).isNull();
    }

    @Test
    void 집계_기간이_1에서_90일을_벗어나면_400() {
        assertThat(fieldOf(() -> service.getSummary(0))).isEqualTo("days");
        assertThat(fieldOf(() -> service.getSummary(91))).isEqualTo("days");
    }

    @Test
    void 멤버십은_없는_회원_404_행이_없으면_FREE_만료된_PRO_는_비활성() {
        assertThatCode404();

        when(mapper.existsMember(2L)).thenReturn(true);
        AdminMembershipResponse free = service.getMembership(2L);
        assertThat(free.planType()).isEqualTo("FREE");
        assertThat(free.proActive()).isFalse();

        when(mapper.findMembership(2L)).thenReturn(new AdminMembershipRow("PRO", NOW.minusMinutes(1), 3, 0, null));
        assertThat(service.getMembership(2L).proActive()).isFalse();
        when(mapper.findMembership(2L)).thenReturn(new AdminMembershipRow("PRO", NOW.plusDays(5), 3, 0, null));
        assertThat(service.getMembership(2L).proActive()).isTrue();
    }

    private void assertThatCode404() {
        try {
            service.getMembership(1L);
            throw new AssertionError("예외가 나지 않았습니다");
        } catch (BusinessException e) {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
        }
    }
}
