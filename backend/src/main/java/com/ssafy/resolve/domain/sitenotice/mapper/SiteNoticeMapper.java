package com.ssafy.resolve.domain.sitenotice.mapper;

import com.ssafy.resolve.domain.sitenotice.dto.SiteNotice;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SiteNoticeMapper {

    /** starts_at &lt;= now &lt; ends_at 인 공지 (최근 시작순) */
    List<SiteNotice> findActive(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /** phase: ACTIVE / SCHEDULED / ENDED / null(전체) */
    List<SiteNotice> findAll(@Param("phase") String phase, @Param("now") LocalDateTime now,
                             @Param("size") int size, @Param("offset") int offset);

    long countAll(@Param("phase") String phase, @Param("now") LocalDateTime now);

    SiteNotice findById(@Param("noticeId") Long noticeId);

    void insert(SiteNotice notice);

    int update(SiteNotice notice);

    int delete(@Param("noticeId") Long noticeId);
}
