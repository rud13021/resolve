package com.ssafy.resolve.domain.admin.dto;

/** 상품별 결제 완료 매출. planName 은 지금 상품 목록의 이름 (없어진 상품이면 null) */
public record AdminPlanRevenue(String planCode, String planName, long orders, long revenue) {
}
