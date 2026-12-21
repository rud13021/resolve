package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminChallengeSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminChallengeSummaryResponse;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AdminChallengeMapper {

    List<AdminChallengeSummaryResponse> findAll(AdminChallengeSearchCondition condition);

    long countAll(AdminChallengeSearchCondition condition);

    AdminChallengeSummaryResponse findSummaryById(@Param("challengeId") Long challengeId,
                                                  @Param("today") LocalDate today);

    /** 강제 종료: 종료일만 바꾼다 (호출 전에 challenge 행을 잠근다) */
    int updateEndDate(@Param("challengeId") Long challengeId, @Param("endDate") LocalDate endDate);
}
