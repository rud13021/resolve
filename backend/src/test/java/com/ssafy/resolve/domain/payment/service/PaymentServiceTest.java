package com.ssafy.resolve.domain.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.payment.client.TossPaymentsClient;
import com.ssafy.resolve.domain.payment.client.TossPaymentsClient.TossConfirmResult;
import com.ssafy.resolve.domain.payment.dto.MemberMembership;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.ConfirmRequest;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.ConfirmResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentOrder;
import com.ssafy.resolve.domain.payment.mapper.PaymentMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.ssafy.resolve.domain.payment.dto.AiQuotaReservation;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    @Mock
    private PaymentMapper paymentMapper;
    @Mock
    private MemberService memberService;
    @Mock
    private TossPaymentsClient tossPaymentsClient;

    @InjectMocks
    private PaymentService paymentService;

    @Test
    @DisplayName("결제 승인 시 서버 저장 금액과 요청 금액이 다르면 FAILED 처리 후 예외를 던진다")
    void confirmOrder_amountMismatch_throwsAndMarksFailed() {
        PaymentOrder order = PaymentOrder.builder()
                .orderId("RS-1")
                .memberId(1L)
                .planCode("PRO_30D")
                .orderName("Re:Solve PRO 30일")
                .amount(5900)
                .grantedDays(30)
                .grantedCredit(0)
                .status("READY")
                .build();
        ConfirmRequest req = mock(ConfirmRequest.class);
        when(req.orderId()).thenReturn("RS-1");
        when(req.amount()).thenReturn(100);
        when(paymentMapper.findOrderByOrderIdForUpdate("RS-1")).thenReturn(order);

        assertThatThrownBy(() -> paymentService.confirmOrder(1L, req))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);

        verify(paymentMapper).updateOrderStatus("RS-1", "FAILED");
        verify(tossPaymentsClient, never()).confirmPayment(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("결제 승인 성공 시 PRO 기간이 즉시 지급된다")
    void confirmOrder_success_grantsProDays() {
        LocalDateTime now = LocalDateTime.now(KST);
        PaymentOrder order = PaymentOrder.builder()
                .orderId("RS-2")
                .memberId(1L)
                .planCode("PRO_30D")
                .orderName("Re:Solve PRO 30일")
                .amount(5900)
                .grantedDays(30)
                .grantedCredit(0)
                .status("READY")
                .build();
        MemberMembership membership = new MemberMembership();
        membership.setPlanType("FREE");
        membership.setAiCredits(0);

        ConfirmRequest req = mock(ConfirmRequest.class);
        when(req.orderId()).thenReturn("RS-2");
        when(req.paymentKey()).thenReturn("pk_123");
        when(req.amount()).thenReturn(5900);

        TossConfirmResult tossRes = mock(TossConfirmResult.class);
        when(tossRes.method()).thenReturn("카드");
        when(tossRes.receiptUrl()).thenReturn("https://receipt.test/1");
        when(tossRes.approvedAt()).thenReturn(now);

        when(paymentMapper.findOrderByOrderIdForUpdate("RS-2")).thenReturn(order);
        when(tossPaymentsClient.confirmPayment("pk_123", "RS-2", 5900)).thenReturn(tossRes);
        when(paymentMapper.findMembershipForUpdate(1L)).thenReturn(membership);

        ConfirmResponse res = paymentService.confirmOrder(1L, req);

        assertThat(res.order().status()).isEqualTo("DONE");
        assertThat(res.order().cancelable()).isTrue();
        assertThat(res.membership().proActive()).isTrue();
        assertThat(membership.getPlanType()).isEqualTo("PRO");
        assertThat(membership.getProExpiresAt()).isAfter(now.plusDays(29));
    }

    @Test
    @DisplayName("이미 만료된 PRO 패스는 새 패스를 구매했더라도 전액 취소가 거절된다")
    void cancelOrder_expiredProPass_rejected() {
        LocalDateTime now = LocalDateTime.now(KST);
        PaymentOrder expiredOrder = PaymentOrder.builder()
                .orderId("RS-OLD")
                .memberId(1L)
                .planCode("PRO_30D")
                .amount(5900)
                .grantedDays(30)
                .grantedCredit(0)
                .status("DONE")
                .build();
        expiredOrder.setPaymentKey("pk_old");
        expiredOrder.setApprovedAt(now.minusDays(35));

        MemberMembership activeNewPass = new MemberMembership();
        activeNewPass.setPlanType("PRO");
        activeNewPass.setProExpiresAt(now.plusDays(25));

        when(paymentMapper.findOrderByOrderIdForUpdate("RS-OLD")).thenReturn(expiredOrder);
        when(paymentMapper.findMembershipForUpdate(1L)).thenReturn(activeNewPass);

        assertThat(paymentService.isOrderCancelable(expiredOrder, activeNewPass, now)).isFalse();
        assertThatThrownBy(() -> paymentService.cancelOrder(1L, "RS-OLD", "단순 변심"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PAYMENT_CANCEL_NOT_ALLOWED);

        verify(tossPaymentsClient, never()).cancelPayment(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("승인 후 24시간을 초과해 사용 중인 PRO 패스는 전액 취소가 거절된다")
    void cancelOrder_usedOver24HoursProPass_rejected() {
        LocalDateTime now = LocalDateTime.now(KST);
        PaymentOrder usedOrder = PaymentOrder.builder()
                .orderId("RS-USED")
                .memberId(1L)
                .planCode("PRO_30D")
                .amount(5900)
                .grantedDays(30)
                .grantedCredit(0)
                .status("DONE")
                .build();
        usedOrder.setPaymentKey("pk_used");
        usedOrder.setApprovedAt(now.minusDays(3));

        MemberMembership membership = new MemberMembership();
        membership.setPlanType("PRO");
        membership.setProExpiresAt(now.plusDays(27));

        assertThat(paymentService.isOrderCancelable(usedOrder, membership, now)).isFalse();
    }

    @Test
    @DisplayName("승인 직후 24시간 이내 미만료 PRO 패스는 전액 취소가 허용되고 혜택이 회수된다")
    void cancelOrder_within24HoursProPass_succeeds() {
        LocalDateTime now = LocalDateTime.now(KST);
        PaymentOrder freshOrder = PaymentOrder.builder()
                .orderId("RS-FRESH")
                .memberId(1L)
                .planCode("PRO_30D")
                .amount(5900)
                .grantedDays(30)
                .grantedCredit(0)
                .status("DONE")
                .build();
        freshOrder.setPaymentKey("pk_fresh");
        freshOrder.setApprovedAt(now.minusMinutes(10));

        MemberMembership membership = new MemberMembership();
        membership.setPlanType("PRO");
        membership.setProExpiresAt(now.plusDays(30).minusMinutes(10));

        when(paymentMapper.findOrderByOrderIdForUpdate("RS-FRESH")).thenReturn(freshOrder);
        when(paymentMapper.findMembershipForUpdate(1L)).thenReturn(membership);

        ConfirmResponse res = paymentService.cancelOrder(1L, "RS-FRESH", "테스트 취소");

        assertThat(res.order().status()).isEqualTo("CANCELED");
        assertThat(res.membership().proActive()).isFalse();
        assertThat(membership.getPlanType()).isEqualTo("FREE");
        verify(tossPaymentsClient).cancelPayment(eq("pk_fresh"), eq("테스트 취소"), eq("cancel-RS-FRESH"));
    }

    @Test
    @DisplayName("AI 쿼터 예약 차감: 무료 5회 소진 후 영구 크레딧이 1 차감된다")
    void reserveAiQuota_freeExhausted_consumesCredit() {
        LocalDate today = LocalDate.now(KST);
        MemberMembership m = new MemberMembership();
        m.setPlanType("FREE");
        m.setDailyUsageDate(today);
        m.setDailyFreeUsed(5);
        m.setAiCredits(2);

        when(paymentMapper.findMembershipForUpdate(1L)).thenReturn(m);

        AiQuotaReservation reservation = paymentService.reserveAiQuota(1L);

        assertThat(reservation.source()).isEqualTo(AiQuotaReservation.Source.CREDIT);
        assertThat(m.getDailyFreeUsed()).isEqualTo(5);
        assertThat(m.getAiCredits()).isEqualTo(1);
        verify(paymentMapper).updateMembership(m);
    }

    @Test
    @DisplayName("AI 쿼터 예약 차감: 활성 PRO 회원은 무료 횟수와 크레딧이 차감되지 않는다")
    void reserveAiQuota_activePro_notConsumed() {
        LocalDateTime now = LocalDateTime.now(KST);
        MemberMembership m = new MemberMembership();
        m.setPlanType("PRO");
        m.setProExpiresAt(now.plusDays(10));
        m.setDailyFreeUsed(0);
        m.setAiCredits(3);

        when(paymentMapper.findMembershipForUpdate(1L)).thenReturn(m);

        AiQuotaReservation reservation = paymentService.reserveAiQuota(1L);

        assertThat(reservation.source()).isEqualTo(AiQuotaReservation.Source.PRO);
        assertThat(m.getDailyFreeUsed()).isEqualTo(0);
        assertThat(m.getAiCredits()).isEqualTo(3);
        verify(paymentMapper, never()).updateMembership(m);
    }
}