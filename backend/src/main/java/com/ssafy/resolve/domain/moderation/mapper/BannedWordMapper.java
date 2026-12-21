package com.ssafy.resolve.domain.moderation.mapper;

import com.ssafy.resolve.domain.moderation.dto.BannedWord;
import com.ssafy.resolve.domain.moderation.dto.BannedWordInsert;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BannedWordMapper {

    /** 검사용: 등록된 단어 전부 */
    List<String> findAllWords();

    List<BannedWord> findAll(@Param("keyword") String keyword, @Param("size") int size, @Param("offset") int offset);

    long countAll(@Param("keyword") String keyword);

    BannedWord findById(@Param("wordId") Long wordId);

    void insert(BannedWordInsert word);

    int update(@Param("wordId") Long wordId, @Param("word") String word);

    int delete(@Param("wordId") Long wordId);
}
