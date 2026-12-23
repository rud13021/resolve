package com.ssafy.resolve.domain.problem.mapper;

import com.ssafy.resolve.domain.problem.dto.ConceptSummaryResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemDetailResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemListItemResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemSearchCondition;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProblemMapper {

    List<ProblemListItemResponse> findAll(ProblemSearchCondition condition);

    long countAll(ProblemSearchCondition condition);

    ProblemDetailResponse findById(@Param("problemId") Long problemId);

    List<Map<String,Object>> findConceptTreeWithStatus(
            @Param("rootConceptId") Integer rootConceptId,
            @Param("memberId") Long memberId);

    List<ProblemListItemResponse> findTwinProblems(
            @Param("problemId") Long problemId,
            @Param("conceptId") Integer conceptId,
            @Param("limit") int limit);

    List<ProblemListItemResponse> findSteppingStoneProblems(
            @Param("prereqIds") List<Integer> prereqIds,
            @Param("limit") int limit);

    List<ProblemDetailResponse> findDiagnosticProblems(
            @Param("school") String school,
            @Param("limit") int limit);

    ConceptSummaryResponse findConceptById(@Param("conceptId") Integer conceptId);

    List<ConceptSummaryResponse> findDirectPrerequisites(@Param("conceptId") Integer conceptId);

    List<ConceptSummaryResponse> findDirectNextConcepts(@Param("conceptId") Integer conceptId);

    List<ProblemListItemResponse> findProblemsByConceptId(
            @Param("conceptId") Integer conceptId,
            @Param("limit") int limit);

    List<String> findDistinctSchools();

    List<String> findDistinctCategories();
    
    List<ProblemListItemResponse> findFallbackSteppingStones(
            @Param("category") String category,
            @Param("problemId") Long problemId,
            @Param("conceptId") Integer conceptId,
            @Param("limit") int limit);
    
    boolean existsSubmission(@Param("memberId") Long memberId, @Param("problemId") Long problemId);
}