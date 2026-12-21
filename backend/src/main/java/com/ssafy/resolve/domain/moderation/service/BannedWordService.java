package com.ssafy.resolve.domain.moderation.service;

import com.ssafy.resolve.domain.moderation.mapper.BannedWordMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 게시글 · 댓글 금칙어 검사 (F1335). 대소문자 · 공백(줄바꿈 · 폭 없는 공백 포함)을 무시한 부분 일치로 본다.
 * 걸리면 400 BANNED_WORD_INCLUDED. 메시지에 어떤 단어인지는 넣지 않는다. (field 로 제목 · 본문만 알려 준다)
 * 단어 목록은 관리자가 바꾸면 바로 반영되도록 매번 읽는다. (작성 · 수정 때만 읽고, 목록이 작다)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BannedWordService {

    private static final Pattern IGNORED = Pattern.compile("[\\s\\u200B-\\u200D\\u2060\\uFEFF]+");

    private final BannedWordMapper bannedWordMapper;

    /**
     * 각 텍스트에 금칙어가 들어 있는지 본다. fieldsAndTexts 는 (field, text) 쌍: 예) check("title", title, "content", content)
     * 처음 걸린 칸의 field 로 400 을 던진다.
     */
    public void check(String... fieldsAndTexts) {
        if (fieldsAndTexts.length % 2 != 0) {
            throw new IllegalArgumentException("field · text 쌍으로 넘겨야 합니다.");
        }
        List<String> words = bannedWordMapper.findAllWords().stream()
                .map(BannedWordService::normalize)
                .filter(word -> !word.isEmpty())
                .toList();
        if (words.isEmpty()) {
            return;
        }
        for (int i = 0; i < fieldsAndTexts.length; i += 2) {
            String text = fieldsAndTexts[i + 1];
            if (text == null) {
                continue;
            }
            String normalized = normalize(text);
            for (String word : words) {
                if (normalized.contains(word)) {
                    throw new BusinessException(ErrorCode.BANNED_WORD_INCLUDED,
                            ErrorCode.BANNED_WORD_INCLUDED.getMessage(), fieldsAndTexts[i]);
                }
            }
        }
    }

    /** 비교용: 소문자로 바꾸고 공백을 모두 뺀다 */
    public static String normalize(String text) {
        return text == null ? "" : IGNORED.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("");
    }
}
