package com.ssafy.resolve.domain.study.mapper;

import com.ssafy.resolve.domain.study.dto.StudyLogDetail;
import com.ssafy.resolve.domain.study.dto.WrongNoteItemResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WrongNoteMapper {

    List<WrongNoteItemResponse> findWrongNotes(
            @Param("memberId") Long memberId,
            @Param("category") String category,
            @Param("wrongReason") String wrongReason,
            @Param("resolved") Boolean resolved,
            @Param("size") int size,
            @Param("offset") int offset);

    long countWrongNotes(
            @Param("memberId") Long memberId,
            @Param("category") String category,
            @Param("wrongReason") String wrongReason,
            @Param("resolved") Boolean resolved);

    WrongNoteItemResponse findWrongNoteById(
            @Param("memberId") Long memberId,
            @Param("detailId") Long detailId);

    StudyLogDetail findDetailById(@Param("detailId") Long detailId);

    int updateWrongNote(
            @Param("detailId") Long detailId,
            @Param("wrongReason") String wrongReason,
            @Param("wrongMemo") String wrongMemo,
            @Param("resolved") Boolean resolved);

    int markResolved(@Param("detailId") Long detailId);

    int removeWrongNote(@Param("detailId") Long detailId);
}