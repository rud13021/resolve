package com.ssafy.resolve.domain.ai.mapper;

import com.ssafy.resolve.domain.ai.dto.AiCallLog;
import org.apache.ibatis.annotations.Mapper;

/** AI 서버 호출 기록 (ai_call_log). 조회는 관리자 통계(AdminAiMapper)에서 한다. */
@Mapper
public interface AiCallLogMapper {

    int insert(AiCallLog log);
}
