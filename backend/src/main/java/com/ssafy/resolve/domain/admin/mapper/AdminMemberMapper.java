package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminMemberDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminMemberSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminMemberSummaryResponse;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 관리자 회원 관리 (F1318). 비밀번호 컬럼은 어떤 쿼리에서도 조회하지 않는다. */
@Mapper
public interface AdminMemberMapper {

    List<AdminMemberSummaryResponse> findAll(AdminMemberSearchCondition condition);

    long countAll(AdminMemberSearchCondition condition);

    /** 없는 회원이면 null */
    AdminMemberDetailResponse findDetailById(Long memberId);

    /** 일반 회원(ROLE_USER)이고 탈퇴하지 않은 회원만 정지된다. 바뀐 행 수 반환 */
    int suspend(@Param("memberId") Long memberId, @Param("reason") String reason,
                @Param("suspendedAt") LocalDateTime suspendedAt, @Param("adminId") Long adminId);

    /** 정지 해제 (정지 정보를 비운다). suspend 와 같은 대상 조건. 바뀐 행 수 반환 */
    int activate(@Param("memberId") Long memberId);
}
