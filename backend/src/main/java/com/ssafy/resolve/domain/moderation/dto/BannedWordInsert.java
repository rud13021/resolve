package com.ssafy.resolve.domain.moderation.dto;

import lombok.Getter;
import lombok.Setter;

/** 금칙어 저장용 (생성 키를 받는다) */
@Getter
@Setter
public class BannedWordInsert {

    private Long wordId;
    private String word;
    private Long createdBy;

    public BannedWordInsert(String word, Long createdBy) {
        this.word = word;
        this.createdBy = createdBy;
    }
}
