package com.ssafy.resolve.domain.payment.mapper;

import com.ssafy.resolve.domain.payment.dto.MemberMembership;
import com.ssafy.resolve.domain.payment.dto.PaymentOrder;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PaymentMapper {

    void insertMembershipIfAbsent(@Param("memberId") Long memberId);

    MemberMembership findMembershipByMemberId(@Param("memberId") Long memberId);

    MemberMembership findMembershipForUpdate(@Param("memberId") Long memberId);

    void updateMembership(MemberMembership membership);

    void insertOrder(PaymentOrder order);

    PaymentOrder findOrderByOrderIdForUpdate(@Param("orderId") String orderId);

    List<PaymentOrder> findOrdersByMember(
            @Param("memberId") Long memberId,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countOrdersByMember(@Param("memberId") Long memberId);

    void updateOrderDone(
            @Param("orderId") String orderId,
            @Param("paymentKey") String paymentKey,
            @Param("method") String method,
            @Param("receiptUrl") String receiptUrl,
            @Param("approvedAt") LocalDateTime approvedAt
    );

    void updateOrderCanceled(
            @Param("orderId") String orderId,
            @Param("cancelReason") String cancelReason,
            @Param("canceledAt") LocalDateTime canceledAt
    );

    void updateOrderStatus(
            @Param("orderId") String orderId,
            @Param("status") String status
    );
}