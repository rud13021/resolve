package com.ssafy.resolve.domain.admin.service;

import static com.ssafy.resolve.domain.admin.service.AdminAuditService.detail;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminBannedWordRequest;
import com.ssafy.resolve.domain.moderation.dto.BannedWord;
import com.ssafy.resolve.domain.moderation.dto.BannedWordInsert;
import com.ssafy.resolve.domain.moderation.mapper.BannedWordMapper;
import com.ssafy.resolve.domain.moderation.service.BannedWordService;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 금칙어 관리 (F1335). 단어는 앞뒤 공백을 빼고 2 ~ 50자. 대소문자 · 공백만 다른 같은 단어는 409.
 * 바꾸면 다음 글 · 댓글 작성 · 수정부터 바로 적용된다. (이미 올라간 글은 다시 검사하지 않는다)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminBannedWordService {

    static final int MAX_PAGE_SIZE = 100;
    static final int MIN_LENGTH = 2;

    private final BannedWordMapper bannedWordMapper;
    private final AdminAuditService adminAuditService;

    public PageResponse<BannedWord> getWords(String keyword, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String safeKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        return PageResponse.of(bannedWordMapper.findAll(safeKeyword, safeSize, safePage * safeSize), safePage, safeSize,
                bannedWordMapper.countAll(safeKeyword));
    }

    @Transactional
    public BannedWord addWord(Long adminId, AdminBannedWordRequest request) {
        String word = validated(request, null);
        BannedWordInsert insert = new BannedWordInsert(word, adminId);
        try {
            bannedWordMapper.insert(insert);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.BANNED_WORD_DUPLICATE);
        }
        adminAuditService.record(adminId, AdminActionType.BANNED_WORD_ADD, insert.getWordId(), detail("word", word));
        return bannedWordMapper.findById(insert.getWordId());
    }

    @Transactional
    public BannedWord updateWord(Long adminId, Long wordId, AdminBannedWordRequest request) {
        BannedWord before = findOrThrow(wordId);
        String word = validated(request, wordId);
        if (word.equals(before.word())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "바꿀 내용이 없습니다.", "word");
        }
        try {
            bannedWordMapper.update(wordId, word);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.BANNED_WORD_DUPLICATE);
        }
        adminAuditService.record(adminId, AdminActionType.BANNED_WORD_UPDATE, wordId,
                detail("previousWord", before.word(), "word", word));
        return bannedWordMapper.findById(wordId);
    }

    @Transactional
    public void deleteWord(Long adminId, Long wordId) {
        BannedWord word = findOrThrow(wordId);
        bannedWordMapper.delete(wordId);
        adminAuditService.record(adminId, AdminActionType.BANNED_WORD_DELETE, wordId, detail("word", word.word()));
    }

    private BannedWord findOrThrow(Long wordId) {
        BannedWord word = bannedWordMapper.findById(wordId);
        if (word == null) {
            throw new BusinessException(ErrorCode.BANNED_WORD_NOT_FOUND);
        }
        return word;
    }

    /** 앞뒤 공백 제거 · 길이 확인 · (공백 · 대소문자를 무시한) 중복 확인. excludeId 는 수정 중인 자기 자신 */
    private String validated(AdminBannedWordRequest request, Long excludeId) {
        String word = request.word().trim();
        String normalized = BannedWordService.normalize(word);
        if (word.length() > 50 || normalized.length() < MIN_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "금칙어는 2 ~ 50자로 입력해 주세요.", "word");
        }
        boolean duplicate = bannedWordMapper.findAll(null, Integer.MAX_VALUE, 0).stream()
                .filter(w -> !w.wordId().equals(excludeId))
                .anyMatch(w -> BannedWordService.normalize(w.word()).equals(normalized));
        if (duplicate) {
            throw new BusinessException(ErrorCode.BANNED_WORD_DUPLICATE);
        }
        return word;
    }
}
