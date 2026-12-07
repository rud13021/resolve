package com.ssafy.resolve.domain.study.util;

import java.util.Map;

public final class AnswerGrader {

    private static final Map<String, String> NUMBER_TO_CIRCLE = Map.of(
            "1", "①",
            "2", "②",
            "3", "③",
            "4", "④",
            "5", "⑤"
    );

    private AnswerGrader() {
    }

    public static boolean isCorrect(String submittedAnswer, String correctAnswer) {
        if (submittedAnswer == null || correctAnswer == null) {
            return false;
        }
        String normSubmitted = normalize(submittedAnswer);
        String normCorrect = normalize(correctAnswer);
        if (normSubmitted.equalsIgnoreCase(normCorrect)) {
            return true;
        }
        String circled = NUMBER_TO_CIRCLE.get(normSubmitted);
        return circled != null && circled.equals(normCorrect);
    }

    private static String normalize(String raw) {
        return raw.trim()
                .replace("$", "")
                .replaceAll("\\s+", "");
    }
}