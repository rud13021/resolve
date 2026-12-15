package com.ssafy.resolve.domain.challenge.mapper;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.ProgressUnit;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 진행도 반영 · 재동기화 (설계 §5). 중복 방지는 원장 유니크 키(uk_progress_unit) + INSERT IGNORE 로만 한다. */
@Mapper
public interface ChallengeProgressMapper {

    /** ① 내가 IN_PROGRESS 로 참여 중이고 오늘이 기간 안이며 유형 · 영역이 맞는 챌린지 (FOR SHARE, challenge_id 순) */
    List<Challenge> lockActiveChallenges(@Param("memberId") Long memberId,
                                         @Param("today") LocalDate today,
                                         @Param("goalTypes") List<String> goalTypes,
                                         @Param("category") String category);

    /** ② 내 참여 행 (status = IN_PROGRESS 만, FOR UPDATE, challenge_id 순) */
    List<ChallengeParticipant> lockMyParticipations(@Param("memberId") Long memberId,
                                                    @Param("challengeIds") List<Long> challengeIds);

    /** STUDY_DAYS: [from, to) 사이 서로 다른 문제 수. category 가 null 이면 전체 영역 */
    int countDistinctProblemsOn(@Param("memberId") Long memberId,
                                @Param("from") LocalDateTime from,
                                @Param("to") LocalDateTime to,
                                @Param("category") String category);

    /** ③ 원장 1행. 새 단위면 1, 이미 있으면 0 */
    int insertProgressIgnore(@Param("participantId") Long participantId,
                             @Param("unitKey") String unitKey,
                             @Param("activityDate") LocalDate activityDate,
                             @Param("sourceDetailId") Long sourceDetailId);

    /** ④ 진행도 반영. 잠근 행을 보고 Java 에서 계산한 값을 넣는다 (단일 테이블 UPDATE) */
    int updateProgress(@Param("participantId") Long participantId,
                       @Param("currentCount") int currentCount,
                       @Param("progressRate") BigDecimal progressRate,
                       @Param("status") String status,
                       @Param("completedAt") LocalDateTime completedAt);

    /** 재동기화: SOLVE_COUNT / CORRECT_COUNT 단위 (문제별 첫 풀이) */
    List<ProgressUnit> findProblemUnits(@Param("memberId") Long memberId,
                                        @Param("from") LocalDateTime from,
                                        @Param("to") LocalDateTime to,
                                        @Param("correctOnly") boolean correctOnly,
                                        @Param("category") String category);

    /** 재동기화: STUDY_DAYS 단위 (그날 서로 다른 문제 dailyMin 개 이상) */
    List<ProgressUnit> findDayUnits(@Param("memberId") Long memberId,
                                    @Param("from") LocalDateTime from,
                                    @Param("to") LocalDateTime to,
                                    @Param("category") String category,
                                    @Param("dailyMin") int dailyMin);

    /** 재동기화: 빠진 단위만 들어간다. 들어간 행 수를 돌려준다 */
    int insertProgressUnitsIgnore(@Param("participantId") Long participantId, @Param("units") List<ProgressUnit> units);

    int countProgress(@Param("participantId") Long participantId);

    /** 연속형: 원장의 인정 날짜 (중복 없이, 날짜 순). 레거시 행(날짜 없음)은 빠진다 */
    List<LocalDate> findLedgerDates(@Param("participantId") Long participantId);

    /** ⑤ 등급 도달 1행 (§14-3). 처음 닿은 단계면 1, 이미 있으면 0 */
    int insertTierIgnore(@Param("participantId") Long participantId,
                         @Param("tier") String tier,
                         @Param("reachedAt") LocalDateTime reachedAt);
}
