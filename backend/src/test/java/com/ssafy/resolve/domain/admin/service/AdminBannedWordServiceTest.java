package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminBannedWordRequest;
import com.ssafy.resolve.domain.moderation.dto.BannedWord;
import com.ssafy.resolve.domain.moderation.dto.BannedWordInsert;
import com.ssafy.resolve.domain.moderation.mapper.BannedWordMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class AdminBannedWordServiceTest {

    private static final Long ADMIN = 1L;

    private BannedWordMapper mapper;
    private AdminAuditService audit;
    private AdminBannedWordService service;

    @BeforeEach
    void setUp() {
        mapper = mock(BannedWordMapper.class);
        audit = mock(AdminAuditService.class);
        service = new AdminBannedWordService(mapper, audit);
        when(mapper.findAll(isNull(), anyInt(), eq(0))).thenReturn(List.of(word(3L, "Bad Word")));
    }

    private static BannedWord word(Long id, String word) {
        return new BannedWord(id, word, ADMIN, "관리자", null, null);
    }

    private static ErrorCode codeOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
        throw new AssertionError("예외가 나지 않았습니다");
    }

    @Test
    void 등록은_앞뒤_공백을_빼고_활동_로그를_남긴다() {
        doAnswer(inv -> {
            ((BannedWordInsert) inv.getArgument(0)).setWordId(9L);
            return null;
        }).when(mapper).insert(any());
        when(mapper.findById(9L)).thenReturn(word(9L, "욕설"));

        service.addWord(ADMIN, new AdminBannedWordRequest("  욕설 "));

        verify(mapper).insert(org.mockito.ArgumentMatchers.argThat(w -> w.getWord().equals("욕설")
                && w.getCreatedBy().equals(ADMIN)));
        verify(audit).record(ADMIN, AdminActionType.BANNED_WORD_ADD, 9L, Map.of("word", "욕설"));
    }

    @Test
    void 공백을_뺀_길이가_2자_미만이면_400() {
        assertThatThrownBy(() -> service.addWord(ADMIN, new AdminBannedWordRequest(" a ")))
                .satisfies(e -> assertThat(((BusinessException) e).getField()).isEqualTo("word"));
        verify(mapper, never()).insert(any());
    }

    @Test
    void 대소문자_공백만_다른_같은_단어는_409() {
        assertThat(codeOf(() -> service.addWord(ADMIN, new AdminBannedWordRequest("badword"))))
                .isEqualTo(ErrorCode.BANNED_WORD_DUPLICATE);
        verify(mapper, never()).insert(any());
    }

    @Test
    void DB_유니크_충돌도_409() {
        doThrow(new DuplicateKeyException("dup")).when(mapper).insert(any());
        assertThat(codeOf(() -> service.addWord(ADMIN, new AdminBannedWordRequest("새단어"))))
                .isEqualTo(ErrorCode.BANNED_WORD_DUPLICATE);
        verify(audit, never()).record(anyLong(), any(), anyLong(), any());
    }

    @Test
    void 수정은_자기_자신과의_중복은_보지_않고_같은_값이면_400_없는_단어는_404() {
        when(mapper.findById(3L)).thenReturn(word(3L, "Bad Word"));
        assertThat(codeOf(() -> service.updateWord(ADMIN, 3L, new AdminBannedWordRequest("Bad Word"))))
                .isEqualTo(ErrorCode.INVALID_INPUT);

        service.updateWord(ADMIN, 3L, new AdminBannedWordRequest("BAD  WORD"));
        verify(mapper).update(3L, "BAD  WORD");
        verify(audit).record(ADMIN, AdminActionType.BANNED_WORD_UPDATE, 3L,
                Map.of("previousWord", "Bad Word", "word", "BAD  WORD"));

        assertThat(codeOf(() -> service.updateWord(ADMIN, 99L, new AdminBannedWordRequest("다른말"))))
                .isEqualTo(ErrorCode.BANNED_WORD_NOT_FOUND);
    }

    @Test
    void 삭제는_단어를_로그에_남기고_없는_단어는_404() {
        when(mapper.findById(3L)).thenReturn(word(3L, "Bad Word"));
        service.deleteWord(ADMIN, 3L);
        verify(mapper).delete(3L);
        verify(audit).record(ADMIN, AdminActionType.BANNED_WORD_DELETE, 3L, Map.of("word", "Bad Word"));

        assertThat(codeOf(() -> service.deleteWord(ADMIN, 99L))).isEqualTo(ErrorCode.BANNED_WORD_NOT_FOUND);
        verify(mapper, never()).delete(99L);
    }
}
