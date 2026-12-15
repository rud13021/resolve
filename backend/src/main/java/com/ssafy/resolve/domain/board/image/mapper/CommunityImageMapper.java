package com.ssafy.resolve.domain.board.image.mapper;

import com.ssafy.resolve.domain.board.image.dto.CommunityImage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 커뮤니티 이미지 기록 (community_image) */
@Mapper
public interface CommunityImageMapper {

    int insert(CommunityImage image);

    /** 최근 hours 시간 안에 회원이 올린 이미지 수 (정리되어 지워진 기록은 세지 않는다) */
    int countRecentUploads(@Param("memberId") Long memberId, @Param("hours") int hours);

    /** 회원이 아직 글 · 댓글에 붙이지 않은(TEMP) 이미지 수 */
    int countTemp(@Param("memberId") Long memberId);

    /**
     * 보기 API 가 보여 줄 수 있는 이미지. 아니면 null.
     * TEMP 이거나, 공개 글 · 공개 글의 공개 댓글에 붙은 ATTACHED 만 돌려준다. (숨김 · 지워진 글의 이미지는 null)
     */
    CommunityImage findViewableByFileName(@Param("fileName") String fileName);
}
