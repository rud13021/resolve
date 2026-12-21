package com.ssafy.resolve.domain.ai.dto;

/** ai_call_log.call_type: Spring Boot 가 부르는 FastAPI 엔드포인트 종류 */
public enum AiCallType {
    /** /api/ai/tutor/diagnose */
    RAG_TUTOR,
    /** /api/ai/vision/grade */
    VISION_GRADING,
    /** /api/ai/report/weekly */
    WEEKLY_REPORT
}
