package com.ssafy.resolve.domain.payment.dto;

import java.time.LocalDate;

/** 먼저 차감한 AI 사용권. 호출이 실패하면 어디서 뺐는지 보고 같은 곳에 돌려준다. */
public record AiQuotaReservation(Source source, LocalDate usageDate) {

    public enum Source {
        PRO, DAILY_FREE, CREDIT
    }
}