package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminMembershipRow;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentDailyRow;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentResponse;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentTotal;
import com.ssafy.resolve.domain.admin.dto.AdminPlanRevenueRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 결제 조회 전용 (payment_order · member_membership 을 읽기만 한다) */
@Mapper
public interface AdminPaymentMapper {

    List<AdminPaymentResponse> findAll(AdminPaymentSearchCondition condition);

    long countAll(AdminPaymentSearchCondition condition);

    /** DONE 주문, 승인일 [from, to) */
    AdminPaymentTotal sumPaid(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** CANCELED 주문, 취소일 [from, to) */
    AdminPaymentTotal sumCanceled(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<AdminPaymentDailyRow> dailyPaid(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<AdminPaymentDailyRow> dailyCanceled(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<AdminPlanRevenueRow> revenueByPlan(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    long countProActive(@Param("now") LocalDateTime now);

    boolean existsMember(@Param("memberId") Long memberId);

    AdminMembershipRow findMembership(@Param("memberId") Long memberId);

    /** 회원의 DONE 주문 전체 합계 */
    AdminPaymentTotal sumPaidByMember(@Param("memberId") Long memberId);
}
