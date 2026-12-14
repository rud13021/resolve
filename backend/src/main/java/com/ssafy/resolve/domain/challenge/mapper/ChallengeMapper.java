package com.ssafy.resolve.domain.challenge.mapper;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.ChallengeRow;
import com.ssafy.resolve.domain.challenge.dto.ChallengeSearchCondition;
import com.ssafy.resolve.domain.challenge.dto.RankingRow;
import com.ssafy.resolve.domain.challenge.dto.TierReachResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 챌린지 · 참여 조회와 개설 · 참여 · 취소 · 삭제.
 * 잠금 순서 (설계 §5-5): challenge → challenge_participant → challenge_progress_log. 쓰기 경로는 모두 이 순서를 지킨다.
 */
@Mapper
public interface ChallengeMapper {

    // ---- 조회 ----

    List<ChallengeRow> findAll(ChallengeSearchCondition condition);

    long countAll(ChallengeSearchCondition condition);

    ChallengeRow findDetail(@Param("challengeId") Long challengeId, @Param("viewerId") Long viewerId);

    /** 상위 limit 명. DROPPED · 탈퇴 회원 제외, current_count DESC → completed_at ASC(NULL 은 뒤) → joined_at ASC */
    List<RankingRow> findRanking(@Param("challengeId") Long challengeId, @Param("viewerId") Long viewerId,
                                 @Param("limit") int limit);

    /** 랭킹 밖에 있을 때 내 순위 (RANK() 와 같은 기준) */
    int findRankOf(@Param("challengeId") Long challengeId, @Param("currentCount") int currentCount,
                   @Param("completedAt") LocalDateTime completedAt);

    List<LocalDate> findActivityDates(@Param("participantId") Long participantId);

    /** 레거시 원장 (L:n, activity_date 없음) 수 */
    int countLegacyUnits(@Param("participantId") Long participantId);

    /** 등급 도달 기록 (낮은 단계부터, §14-3) */
    List<TierReachResponse> findTierHistory(@Param("participantId") Long participantId);

    int countUnitsOn(@Param("participantId") Long participantId, @Param("date") LocalDate date);

    /** math_problems 의 실제 영역 목록 (개설 검증용) */
    List<String> findProblemCategories();

    Challenge findById(@Param("challengeId") Long challengeId);

    ChallengeParticipant findParticipant(@Param("challengeId") Long challengeId, @Param("memberId") Long memberId);

    // ---- 잠금 ----

    Challenge lockForUpdate(@Param("challengeId") Long challengeId);

    Challenge lockForShare(@Param("challengeId") Long challengeId);

    ChallengeParticipant lockParticipant(@Param("challengeId") Long challengeId, @Param("memberId") Long memberId);

    /** 정원 판정용 인원 (IN_PROGRESS + COMPLETED, 탈퇴 회원 제외). 잠금 읽기라 최신 값을 본다. */
    int countSeatsForShare(@Param("challengeId") Long challengeId);

    /** 개설자 외 참여자 중 기여(current_count > 0, DROPPED 포함)가 있는 인원. 참여 행을 잠근다. */
    int countOtherContributorsForUpdate(@Param("challengeId") Long challengeId, @Param("creatorId") Long creatorId);

    // ---- 상한 ----

    /** 내가 연 챌린지 중 종료 전(end_date >= today) 인 것의 수 */
    int countOpenCreatedBy(@Param("memberId") Long memberId, @Param("today") LocalDate today);

    /** 종료 전 챌린지의 IN_PROGRESS 참여 수 */
    int countActiveJoins(@Param("memberId") Long memberId, @Param("today") LocalDate today);

    // ---- 쓰기 ----

    int insertChallenge(Challenge challenge);

    int insertParticipant(ChallengeParticipant participant);

    /** DROPPED → IN_PROGRESS (같은 행 복구, 진행도 유지, counting_since 갱신) */
    int rejoinParticipant(@Param("participantId") Long participantId, @Param("now") LocalDateTime now);

    /** IN_PROGRESS → DROPPED (진행도 · 원장 보존) */
    int dropParticipant(@Param("participantId") Long participantId, @Param("now") LocalDateTime now);

    /** 참여 행 · 진행 원장은 FK CASCADE 로 함께 지워진다. */
    int deleteChallenge(@Param("challengeId") Long challengeId);
}
