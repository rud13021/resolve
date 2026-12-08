package com.ssafy.resolve.domain.trail.mapper;

import com.ssafy.resolve.domain.trail.dto.TrailNodeProblemResponse;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TrailMapper {

    List<Map<String,Object>> findTrailConceptNodes(
            @Param("category") String category,
            @Param("school") String school,
            @Param("memberId") Long memberId);

    List<TrailNodeProblemResponse> findTrailNodeProblems(
            @Param("conceptId") Integer conceptId,
            @Param("school") String school,
            @Param("memberId") Long memberId);
}