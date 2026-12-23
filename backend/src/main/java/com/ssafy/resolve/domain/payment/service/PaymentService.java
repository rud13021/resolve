package com.ssafy.resolve.domain.payment.service;

import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.payment.client.TossPaymentsClient;
import com.ssafy.resolve.domain.payment.client.TossPaymentsClient.TossConfirmResult;
import com.ssafy.resolve.domain.payment.dto.MemberMembership;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.ConfirmRequest;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.ConfirmResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.MembershipStatusResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.OrderResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.PlanResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.PrepareResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentOrder;
import com.ssafy.resolve.domain.payment.dto.PaymentPlan;
import com.ssafy.resolve.domain.payment.mapper.PaymentMapper;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import com.ssafy.resolve.domain.payment.dto.AiQuotaReservation;

@Service
@RequiredArgsConstructor
public class PaymentService {

    public static final int DAILY_FREE_AI_LIMIT = 5;
    private static final Duration PRO_FULL_CANCEL_WINDOW = Duration.ofHours(24);
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter ORDER_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final PaymentMapper paymentMapper;
    private final MemberService memberService;
    private final TossPaymentsClient tossPaymentsClient;

    public List<PlanResponse> getPlans() {
        return Arrays.stream(PaymentPlan.values())
                .map(PlanResponse::from)
                .toList();
    }

    @Transactional
    public MembershipStatusResponse getMembershipStatus(Long memberId) {
        memberService.getActiveMember(memberId);
        paymentMapper.insertMembershipIfAbsent(memberId);
        MemberMembership membership = paymentMapper.findMembershipByMemberId(memberId);
        return toMembershipResponse(membership);
    }

    /**
     * AI 호출 전에 1회를 먼저 차감한다. 남은 것이 없으면 402.
     * 행 잠금(FOR UPDATE) 안에서 확인과 차감을 함께 처리해 동시 요청의 한도 초과를 막는다.
     */
    @Transactional
    public AiQuotaReservation reserveAiQuota(Long memberId) {
        paymentMapper.insertMembershipIfAbsent(memberId);
        MemberMembership m = paymentMapper.findMembershipForUpdate(memberId);
        LocalDateTime now = LocalDateTime.now(KST);
        LocalDate today = now.toLocalDate();

        if (isProActive(m, now)) {
            return new AiQuotaReservation(AiQuotaReservation.Source.PRO, today);
        }

        if (!today.equals(m.getDailyUsageDate())) {
            m.setDailyUsageDate(today);
            m.setDailyFreeUsed(0);
        }

        AiQuotaReservation.Source source;
        if (m.getDailyFreeUsed() < DAILY_FREE_AI_LIMIT) {
            m.setDailyFreeUsed(m.getDailyFreeUsed() + 1);
            source = AiQuotaReservation.Source.DAILY_FREE;
        } else if (m.getAiCredits() > 0) {
            m.setAiCredits(m.getAiCredits() - 1);
            source = AiQuotaReservation.Source.CREDIT;
        } else {
            throw new BusinessException(ErrorCode.AI_QUOTA_EXCEEDED);
        }

        // 만료된 PRO 상태 정리
        if ("PRO".equals(m.getPlanType())) {
            m.setPlanType("FREE");
            m.setProExpiresAt(null);
        }

        paymentMapper.updateMembership(m);
        return new AiQuotaReservation(source, today);
    }

    /**
     * AI 호출이나 결과 저장이 실패했을 때 먼저 뺀 1회를 같은 곳에 돌려준다.
     */
    @Transactional
    public void releaseAiQuota(Long memberId, AiQuotaReservation reservation) {
        if (reservation == null || reservation.source() == AiQuotaReservation.Source.PRO) {
            return;
        }
        MemberMembership m = paymentMapper.findMembershipForUpdate(memberId);
        if (m == null) {
            return;
        }
        if (reservation.source() == AiQuotaReservation.Source.CREDIT) {
            m.setAiCredits(m.getAiCredits() + 1);
        } else if (reservation.usageDate().equals(m.getDailyUsageDate())) {
            m.setDailyFreeUsed(Math.max(0, m.getDailyFreeUsed() - 1));
        }
        paymentMapper.updateMembership(m);
    }

    /**
     * 1단계: 주문 준비 (서버 공식 가격으로 orderId 생성 및 READY 저장)
     */
    @Transactional
    public PrepareResponse prepareOrder(Long memberId, String planCode) {
        Member member = memberService.getActiveMember(memberId);
        PaymentPlan plan = PaymentPlan.fromCode(planCode);

        String orderId = generateOrderId(memberId);
        PaymentOrder order = PaymentOrder.builder()
                .orderId(orderId)
                .memberId(memberId)
                .planCode(plan.getPlanCode())
                .orderName(plan.getName())
                .amount(plan.getAmount())
                .grantedDays(plan.getGrantDays())
                .grantedCredit(plan.getGrantCredits())
                .status("READY")
                .build();
        paymentMapper.insertOrder(order);

        return new PrepareResponse(
                orderId,
                plan.getName(),
                plan.getPlanCode(),
                plan.getAmount(),
                buildCustomerKey(memberId),
                member.getEmail(),
                StringUtils.hasText(member.getName()) ? member.getName() : member.getNickname()
        );
    }

    /**
     * 2단계: 결제 승인 (금액 1원 단위 위변조 검증 -> 토스 승인 API -> PRO/크레딧 즉시 지급)
     */
    @Transactional(noRollbackFor = PaymentAmountMismatchException.class)
    public ConfirmResponse confirmOrder(Long memberId, ConfirmRequest request) {
        memberService.getActiveMember(memberId);

        PaymentOrder order = paymentMapper.findOrderByOrderIdForUpdate(request.orderId());
        if (order == null) {
            throw new BusinessException(ErrorCode.PAYMENT_ORDER_NOT_FOUND);
        }
        if (!order.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        // 새로고침 등 동일 paymentKey 중복 승인 요청은 멱등하게 성공 결과 반환
        if ("DONE".equals(order.getStatus())) {
            if (request.paymentKey().equals(order.getPaymentKey())) {
                MemberMembership current = paymentMapper.findMembershipByMemberId(memberId);
                return new ConfirmResponse(toOrderResponse(order, current), toMembershipResponse(current));
            }
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED);
        }
        if (!"READY".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED);
        }

        // 서버 저장 금액과 클라이언트 전달 금액 대조 (위변조 차단)
        if (!order.getAmount().equals(request.amount())) {
            paymentMapper.updateOrderStatus(order.getOrderId(), "FAILED");
            throw new PaymentAmountMismatchException();
        }

        TossConfirmResult confirmResult = tossPaymentsClient.confirmPayment(
                request.paymentKey(), order.getOrderId(), order.getAmount());

        paymentMapper.updateOrderDone(
                order.getOrderId(),
                request.paymentKey(),
                confirmResult.method(),
                confirmResult.receiptUrl(),
                confirmResult.approvedAt()
        );

        // 멤버십 혜택 즉시 지급
        paymentMapper.insertMembershipIfAbsent(memberId);
        MemberMembership membership = paymentMapper.findMembershipForUpdate(memberId);
        LocalDateTime now = LocalDateTime.now(KST);

        if (order.getGrantedDays() > 0) {
            LocalDateTime base = isProActive(membership, now) ? membership.getProExpiresAt() : now;
            membership.setPlanType("PRO");
            membership.setProExpiresAt(base.plusDays(order.getGrantedDays()));
        }
        if (order.getGrantedCredit() > 0) {
            membership.setAiCredits(membership.getAiCredits() + order.getGrantedCredit());
        }
        paymentMapper.updateMembership(membership);

        order.setStatus("DONE");
        order.setPaymentKey(request.paymentKey());
        order.setMethod(confirmResult.method());
        order.setReceiptUrl(confirmResult.receiptUrl());
        order.setApprovedAt(confirmResult.approvedAt());

        return new ConfirmResponse(toOrderResponse(order, membership), toMembershipResponse(membership));
    }

    /**
     * 3단계: 결제 취소(환불) + 지급 혜택 안전 회수
     */
    @Transactional
    public ConfirmResponse cancelOrder(Long memberId, String orderId, String rawReason) {
        memberService.getActiveMember(memberId);

        PaymentOrder order = paymentMapper.findOrderByOrderIdForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.PAYMENT_ORDER_NOT_FOUND);
        }
        if (!order.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        if (!"DONE".equals(order.getStatus()) || !StringUtils.hasText(order.getPaymentKey())) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED);
        }

        paymentMapper.insertMembershipIfAbsent(memberId);
        MemberMembership membership = paymentMapper.findMembershipForUpdate(memberId);
        LocalDateTime now = LocalDateTime.now(KST);

        // 크레딧 일부 사용, 기간제 패스 만료 또는 24시간 경과 사용 건은 전액 취소 차단
        if (!isOrderCancelable(order, membership, now)) {
            throw new BusinessException(ErrorCode.PAYMENT_CANCEL_NOT_ALLOWED);
        }

        String reason = StringUtils.hasText(rawReason) ? rawReason.trim() : "사용자 요청에 의한 결제 취소";
        tossPaymentsClient.cancelPayment(order.getPaymentKey(), reason, "cancel-" + orderId);

        paymentMapper.updateOrderCanceled(orderId, reason, now);

        if (order.getGrantedCredit() > 0) {
            membership.setAiCredits(Math.max(0, membership.getAiCredits() - order.getGrantedCredit()));
        }
        if (order.getGrantedDays() > 0 && membership.getProExpiresAt() != null) {
            LocalDateTime reduced = membership.getProExpiresAt().minusDays(order.getGrantedDays());
            if (reduced.isAfter(now)) {
                membership.setPlanType("PRO");
                membership.setProExpiresAt(reduced);
            } else {
                membership.setPlanType("FREE");
                membership.setProExpiresAt(null);
            }
        }
        paymentMapper.updateMembership(membership);

        order.setStatus("CANCELED");
        order.setCancelReason(reason);
        order.setCanceledAt(now);

        return new ConfirmResponse(toOrderResponse(order, membership), toMembershipResponse(membership));
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getMyOrders(Long memberId, int page, int size) {
        memberService.getActiveMember(memberId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);

        MemberMembership membership = paymentMapper.findMembershipByMemberId(memberId);
        List<OrderResponse> content = paymentMapper.findOrdersByMember(memberId, safeSize, safePage * safeSize)
                .stream()
                .map(o -> toOrderResponse(o, membership))
                .toList();
        long total = paymentMapper.countOrdersByMember(memberId);
        return PageResponse.of(content, safePage, safeSize, total);
    }

    /**
     * 챌린지 완주 · 등급 달성 보상으로 영구 AI 크레딧을 적립한다.
     * 호출부 트랜잭션(REQUIRED)에 참여하므로, 상위 트랜잭션 롤백 시 함께 롤백된다.
     */
    @Transactional
    public void grantAiCredits(Long memberId, int credits) {
        if (memberId == null || credits <= 0) {
            return;
        }
        paymentMapper.insertMembershipIfAbsent(memberId);
        MemberMembership membership = paymentMapper.findMembershipForUpdate(memberId);
        membership.setAiCredits(membership.getAiCredits() + credits);
        paymentMapper.updateMembership(membership);
    }

    /**
     * 주문 취소(전액 환불) 가능 여부 단일 판정 메서드 (cancelOrder 및 주문 목록 cancelable 공통 사용).
     * - 크레딧 상품: 지급량 이상 보유 중일 때만 허용
     * - 기간제 PRO 패스: 현재 PRO 활성 + 해당 주문 기간 미만료 + 승인 후 24시간 이내일 때만 허용
     */
    boolean isOrderCancelable(PaymentOrder o, MemberMembership membership, LocalDateTime now) {
        if (o == null || !"DONE".equals(o.getStatus()) || !StringUtils.hasText(o.getPaymentKey())) {
            return false;
        }
        if (o.getGrantedCredit() > 0
                && (membership == null || membership.getAiCredits() < o.getGrantedCredit())) {
            return false;
        }
        if (o.getGrantedDays() > 0) {
            if (!isProActive(membership, now)) {
                return false;
            }
            LocalDateTime approvedAt = o.getApprovedAt() != null ? o.getApprovedAt() : o.getCreatedAt();
            if (approvedAt == null) {
                return false;
            }
            if (!approvedAt.plusDays(o.getGrantedDays()).isAfter(now)) {
                return false;
            }
            if (now.isAfter(approvedAt.plus(PRO_FULL_CANCEL_WINDOW))) {
                return false;
            }
        }
        return true;
    }

    private boolean isProActive(MemberMembership m, LocalDateTime now) {
        return m != null
                && "PRO".equals(m.getPlanType())
                && m.getProExpiresAt() != null
                && m.getProExpiresAt().isAfter(now);
    }

    private MembershipStatusResponse toMembershipResponse(MemberMembership m) {
        LocalDateTime now = LocalDateTime.now(KST);
        LocalDate today = now.toLocalDate();

        boolean proActive = isProActive(m, now);
        long remainingProDays = 0L;
        if (proActive) {
            long hours = Math.max(1L, Duration.between(now, m.getProExpiresAt()).toHours());
            remainingProDays = (hours + 23) / 24;
        }

        int usedToday = (m != null && today.equals(m.getDailyUsageDate())) ? m.getDailyFreeUsed() : 0;
        int freeRemaining = Math.max(0, DAILY_FREE_AI_LIMIT - usedToday);
        int credits = m != null ? Math.max(0, m.getAiCredits()) : 0;
        boolean canUseAi = proActive || freeRemaining > 0 || credits > 0;

        return new MembershipStatusResponse(
                proActive ? "PRO" : "FREE",
                proActive,
                proActive ? m.getProExpiresAt() : null,
                remainingProDays,
                DAILY_FREE_AI_LIMIT,
                usedToday,
                freeRemaining,
                credits,
                canUseAi
        );
    }

    private OrderResponse toOrderResponse(PaymentOrder o, MemberMembership membership) {
        boolean cancelable = isOrderCancelable(o, membership, LocalDateTime.now(KST));

        return new OrderResponse(
                o.getPaymentId(),
                o.getOrderId(),
                o.getPlanCode(),
                o.getOrderName(),
                o.getAmount(),
                o.getGrantedDays(),
                o.getGrantedCredit(),
                o.getStatus(),
                o.getMethod(),
                o.getReceiptUrl(),
                o.getCancelReason(),
                o.getApprovedAt(),
                o.getCanceledAt(),
                o.getCreatedAt(),
                cancelable
        );
    }

    private String generateOrderId(Long memberId) {
        String ts = LocalDateTime.now(KST).format(ORDER_DATE_FMT);
        String rand = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return "RS-" + ts + "-" + memberId + "-" + rand;
    }

    private String buildCustomerKey(Long memberId) {
        String seed = "resolve-customer-" + memberId + "-" + tossPaymentsClient.getSecretKeyForCustomerHash();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(seed.getBytes(StandardCharsets.UTF_8));
            return "resolve_u_" + HexFormat.of().formatHex(digest).substring(0, 24);
        } catch (NoSuchAlgorithmException e) {
            return "resolve_u_" + memberId + "_fallback";
        }
    }
}