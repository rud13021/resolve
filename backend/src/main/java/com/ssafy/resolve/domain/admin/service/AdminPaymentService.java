package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminMembershipResponse;
import com.ssafy.resolve.domain.admin.dto.AdminMembershipRow;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentDailyRow;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentDailyStat;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentResponse;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentSummaryResponse;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentTotal;
import com.ssafy.resolve.domain.admin.dto.AdminPlanRevenue;
import com.ssafy.resolve.domain.admin.mapper.AdminPaymentMapper;
import com.ssafy.resolve.domain.payment.dto.PaymentPlan;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 관리자 결제 조회 (F1333). 읽기 전용: 환불 · 결제 취소 · 크레딧 지급 같은 변경 기능은 두지 않는다.
 * 응답에 결제 키 · 영수증 주소 · 카드 정보는 넣지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminPaymentService {

    static final int MAX_PAGE_SIZE = 100;
    static final int RECENT_PAYMENTS = 5;
    static final Set<String> STATUSES = Set.of("READY", "DONE", "CANCELED", "FAILED");

    private final AdminPaymentMapper adminPaymentMapper;
    private final Clock clock;

    /** 주문 목록 (최신순). 기간은 주문일 from ~ to (둘 다 포함) */
    public PageResponse<AdminPaymentResponse> getPayments(String status, String planCode, Long memberId,
                                                          String keyword, LocalDate from, LocalDate to,
                                                          int page, int size) {
        String safeStatus = null;
        if (StringUtils.hasText(status)) {
            safeStatus = status.trim().toUpperCase();
            if (!STATUSES.contains(safeStatus)) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "결제 상태를 다시 골라 주세요.", "status");
            }
        }
        String safePlan = null;
        if (StringUtils.hasText(planCode)) {
            safePlan = planCode.trim().toUpperCase();
            String code = safePlan;
            if (Arrays.stream(PaymentPlan.values()).noneMatch(p -> p.getPlanCode().equals(code))) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "상품을 다시 골라 주세요.", "planCode");
            }
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "시작일이 종료일보다 늦어요.", "from");
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        AdminPaymentSearchCondition condition = new AdminPaymentSearchCondition(
                safeStatus, safePlan, memberId,
                StringUtils.hasText(keyword) ? keyword.trim() : null,
                from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay(),
                safeSize, safePage * safeSize);
        return PageResponse.of(adminPaymentMapper.findAll(condition), safePage, safeSize,
                adminPaymentMapper.countAll(condition));
    }

    /** 최근 days 일(오늘 포함) 매출 집계. days 는 1 ~ 90 (벗어나면 400, field = days) */
    public AdminPaymentSummaryResponse getSummary(int days) {
        AdminStatsService.validateDays(days);
        LocalDate today = LocalDate.now(clock);
        LocalDate fromDate = today.minusDays(days - 1L);
        LocalDateTime from = fromDate.atStartOfDay();
        LocalDateTime to = today.plusDays(1).atStartOfDay();

        AdminPaymentTotal paid = adminPaymentMapper.sumPaid(from, to);
        AdminPaymentTotal canceled = adminPaymentMapper.sumCanceled(from, to);
        Map<LocalDate, AdminPaymentDailyRow> paidByDay = byDate(adminPaymentMapper.dailyPaid(from, to));
        Map<LocalDate, AdminPaymentDailyRow> canceledByDay = byDate(adminPaymentMapper.dailyCanceled(from, to));

        List<AdminPaymentDailyStat> daily = new ArrayList<>(days);
        for (LocalDate date = fromDate; !date.isAfter(today); date = date.plusDays(1)) {
            AdminPaymentDailyRow p = paidByDay.get(date);
            AdminPaymentDailyRow c = canceledByDay.get(date);
            daily.add(new AdminPaymentDailyStat(date,
                    p == null ? 0 : p.amount(), p == null ? 0 : p.orders(),
                    c == null ? 0 : c.amount(), c == null ? 0 : c.orders()));
        }
        List<AdminPlanRevenue> byPlan = adminPaymentMapper.revenueByPlan(from, to).stream()
                .map(row -> new AdminPlanRevenue(row.planCode(), planName(row.planCode()), row.orders(), row.revenue()))
                .toList();
        return new AdminPaymentSummaryResponse(days, paid.amount(), paid.orders(), canceled.amount(),
                canceled.orders(), adminPaymentMapper.countProActive(LocalDateTime.now(clock)), daily, byPlan);
    }

    /** 회원 멤버십 상태. 멤버십 행이 아직 없으면 FREE · 크레딧 0 으로 돌려준다. 없는 회원 404 */
    public AdminMembershipResponse getMembership(Long memberId) {
        if (!adminPaymentMapper.existsMember(memberId)) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        AdminMembershipRow row = adminPaymentMapper.findMembership(memberId);
        AdminPaymentTotal paid = adminPaymentMapper.sumPaidByMember(memberId);
        List<AdminPaymentResponse> recent = adminPaymentMapper.findAll(new AdminPaymentSearchCondition(
                null, null, memberId, null, null, null, RECENT_PAYMENTS, 0));
        LocalDateTime now = LocalDateTime.now(clock);
        if (row == null) {
            return new AdminMembershipResponse(memberId, "FREE", false, null, 0, 0, null,
                    paid.orders(), paid.amount(), recent);
        }
        boolean proActive = "PRO".equals(row.planType()) && row.proExpiresAt() != null && row.proExpiresAt().isAfter(now);
        return new AdminMembershipResponse(memberId, row.planType(), proActive, row.proExpiresAt(), row.aiCredits(),
                row.dailyFreeUsed(), row.dailyUsageDate(), paid.orders(), paid.amount(), recent);
    }

    private static Map<LocalDate, AdminPaymentDailyRow> byDate(List<AdminPaymentDailyRow> rows) {
        return rows.stream().collect(Collectors.toMap(AdminPaymentDailyRow::date, Function.identity()));
    }

    private static String planName(String planCode) {
        return Arrays.stream(PaymentPlan.values())
                .filter(p -> p.getPlanCode().equals(planCode))
                .map(PaymentPlan::getName)
                .findFirst()
                .orElse(null);
    }
}
