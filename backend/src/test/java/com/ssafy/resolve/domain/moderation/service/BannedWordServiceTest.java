package com.ssafy.resolve.domain.moderation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.moderation.mapper.BannedWordMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BannedWordServiceTest {

    private BannedWordMapper mapper;
    private BannedWordService service;

    @BeforeEach
    void setUp() {
        mapper = mock(BannedWordMapper.class);
        service = new BannedWordService(mapper);
        when(mapper.findAllWords()).thenReturn(List.of("Bad Word", "나쁜말"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"this is a bad word", "BADWORD!", "b a d\nw\u200Bord", "정말 나 쁜 말이네"})
    void 대소문자_공백_줄바꿈_폭없는공백을_무시하고_부분_일치면_400(String text) {
        assertThatThrownBy(() -> service.check("content", text))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.BANNED_WORD_INCLUDED);
                    assertThat(be.getField()).isEqualTo("content");
                    assertThat(be.getMessage()).doesNotContain("bad", "Bad", "나쁜");
                });
    }

    @Test
    void 처음_걸린_칸을_field_로_알려_준다() {
        assertThatThrownBy(() -> service.check("title", "평범한 제목", "content", "나쁜말"))
                .satisfies(e -> assertThat(((BusinessException) e).getField()).isEqualTo("content"));
        assertThatThrownBy(() -> service.check("title", "나쁜말", "content", "bad word"))
                .satisfies(e -> assertThat(((BusinessException) e).getField()).isEqualTo("title"));
    }

    @Test
    void 금칙어가_없거나_null_텍스트면_통과() {
        assertThatCode(() -> service.check("title", "깨끗한 제목", "content", null)).doesNotThrowAnyException();
        when(mapper.findAllWords()).thenReturn(List.of());
        assertThatCode(() -> service.check("content", "bad word")).doesNotThrowAnyException();
    }

    @Test
    void field_text_쌍이_아니면_IllegalArgument() {
        assertThatThrownBy(() -> service.check("content")).isInstanceOf(IllegalArgumentException.class);
    }
}
