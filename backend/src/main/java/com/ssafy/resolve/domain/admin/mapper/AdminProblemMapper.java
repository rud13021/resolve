package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminProblemDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemReportResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminProblemSummaryResponse;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 관리자 문제 데이터 관리 (F1320, F1326, F1327). 비활성 문제도 다룬다 (일반 ProblemMapper 는 활성 문제만 출제). */
@Mapper
public interface AdminProblemMapper {

    List<AdminProblemSummaryResponse> findAll(AdminProblemSearchCondition condition);

    long countAll(AdminProblemSearchCondition condition);

    AdminProblemDetailResponse findDetailById(Long problemId);

    int updateActive(@Param("problemId") Long problemId, @Param("active") boolean active);

    /** 네 칸을 한꺼번에 덮어쓴다. 바꾸지 않는 칸은 서비스가 현재 값을 넣어 보낸다. */
    int updateContent(@Param("problemId") Long problemId, @Param("questionText") String questionText,
                      @Param("choices") String choices, @Param("answer") String answer,
                      @Param("solution") String solution);

    /** 제출 minAttempts 회 이상 · 정답률 maxCorrectRate% 미만 (정답률 낮은 순) */
    List<AdminProblemSummaryResponse> findLowAccuracy(@Param("minAttempts") int minAttempts,
                                                      @Param("maxCorrectRate") int maxCorrectRate,
                                                      @Param("limit") int limit);

    /** 오류 신고가 1건 이상인 문제 (전체 신고 많은 순) */
    List<AdminProblemSummaryResponse> findMostReported(@Param("limit") int limit);

    // 문제 오류 신고 (F1326)

    List<AdminProblemReportResponse> findReports(@Param("status") String status, @Param("problemId") Long problemId,
                                                 @Param("size") int size, @Param("offset") long offset);

    long countReports(@Param("status") String status, @Param("problemId") Long problemId);

    AdminProblemReportResponse findReportById(Long problemReportId);

    /** 대기 중인 신고만 처리한다 → 처리한 수 (0 이면 이미 처리됨) */
    int handleReport(@Param("problemReportId") Long problemReportId, @Param("status") String status,
                     @Param("adminId") Long adminId, @Param("handledAt") LocalDateTime handledAt);
}
