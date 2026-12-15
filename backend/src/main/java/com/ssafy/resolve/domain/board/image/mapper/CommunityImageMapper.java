package com.ssafy.resolve.domain.board.image.mapper;

import com.ssafy.resolve.domain.board.image.dto.CommunityImage;
import java.util.Collection;
import java.util.List;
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

    /** 본문에 쓰인 이미지 기록을 잠가서 가져온다. (같은 이미지를 두 글에 동시에 붙이지 못하게) 없는 이름은 빠진다. */
    List<CommunityImage> findByFileNamesForUpdate(@Param("fileNames") Collection<String> fileNames);

    /** 대상(게시글 또는 댓글)에 붙어 있는 이미지를 잠가서 가져온다. */
    List<CommunityImage> findAttachedForUpdate(@Param("boardId") Long boardId, @Param("commentId") Long commentId);

    /** TEMP → ATTACHED, 대상 연결 */
    int attach(@Param("imageIds") Collection<Long> imageIds, @Param("boardId") Long boardId,
               @Param("commentId") Long commentId);

    /** 연결을 끊고 TEMP 로 되돌린다. (수정으로 빠진 이미지 → 정리 작업이 status_at 기준으로 지운다) */
    int detach(@Param("imageIds") Collection<Long> imageIds);

    /**
     * 정리할 이미지 ID (오래된 것부터 limit 개).
     * TEMP 인 채 status_at 이 hours 시간 지난 것 · ATTACHED 인데 글 · 댓글이 지워져 대상이 없는 것
     */
    List<Long> findCleanupTargetIds(@Param("hours") int hours, @Param("limit") int limit);

    /** 지우기 직전에 조건을 다시 확인하며 잠근다. (그 사이 글에 붙었으면 null) */
    CommunityImage findCleanableForUpdate(@Param("imageId") Long imageId, @Param("hours") int hours);

    int deleteById(@Param("imageId") Long imageId);

    boolean existsByStorageKey(@Param("storageKey") String storageKey);
}
