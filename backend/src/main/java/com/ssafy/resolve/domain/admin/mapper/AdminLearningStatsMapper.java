package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminCategoryAccuracy;
import com.ssafy.resolve.domain.admin.dto.AdminConceptAccuracy;
import com.ssafy.resolve.domain.admin.dto.AdminLearnerGroup;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 학습 통계 (F1332). 전체 풀이 기록 집계만 한다. (개별 회원 풀이는 읽어 돌려주지 않는다) */
@Mapper
public interface AdminLearningStatsMapper {

    /** 영역별 풀이 수 · 정답률 (풀이가 있는 영역만, 영역 이름순) */
    List<AdminCategoryAccuracy> findCategoryAccuracy();

    /** 풀이 수가 minAttempts 이상인 개념 중 정답률이 낮은 순 limit 개 */
    List<AdminConceptAccuracy> findWeakConcepts(@Param("minAttempts") int minAttempts, @Param("limit") int limit);

    /** 학교급 · 학년별 활성 일반 회원 수와 since 이후 문제를 푼 회원 수 */
    List<AdminLearnerGroup> findLearnerGroups(@Param("since") LocalDateTime since);
}
