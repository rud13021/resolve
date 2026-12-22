package com.ssafy.resolve.domain.study.util;

import java.util.Arrays;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AnswerGrader {

    private static final Set<String> CIRCLED_CHOICES = Set.of("①", "②", "③", "④", "⑤");
    private static final Pattern LATEX_SPACE_CMD =
            Pattern.compile("\\\\(quad|qquad|enspace|thinspace|negthinspace|displaystyle|left|right|,|;|!|:|\\s)");
    private static final Pattern LATEX_TEXT_WRAPPER =
            Pattern.compile("\\\\(?:text|mathrm|mathbf|rm)\\{([^}]*)\\}");
    private static final Pattern LATEX_LEQ = Pattern.compile("\\\\(?:leqq|leqslant|leq|le)(?![a-zA-Z])");
    private static final Pattern LATEX_GEQ = Pattern.compile("\\\\(?:geqq|geqslant|geq|ge)(?![a-zA-Z])");
    private static final Pattern LATEX_NEQ = Pattern.compile("\\\\(?:neq|ne)(?![a-zA-Z])");
    private static final Pattern LATEX_PM = Pattern.compile("\\\\pm(?![a-zA-Z])");
    private static final Pattern LATEX_TIMES = Pattern.compile("\\\\times(?![a-zA-Z])");
    private static final Pattern LATEX_DIV = Pattern.compile("\\\\div(?![a-zA-Z])");
    private static final Pattern LATEX_PI = Pattern.compile("\\\\pi(?![a-zA-Z])");
    private static final Pattern LATEX_DEGREE =
            Pattern.compile("\\^\\{\\s*\\\\circ\\s*\\}|\\^\\\\circ|(?<=[0-9])\\\\circ");
    private static final Pattern LATEX_SQRT_BRACED = Pattern.compile("\\\\sqrt\\{([^{}]+)\\}");
    private static final Pattern LATEX_SQRT_PLAIN = Pattern.compile("\\\\sqrt\\s*([0-9a-zA-Z])");
    private static final Pattern UNICODE_SQRT_PAREN = Pattern.compile("√\\s*\\(([^()]+)\\)");
    private static final Pattern UNICODE_SQRT_TOKEN = Pattern.compile("√\\s*([0-9]+(?:\\.[0-9]+)?|[a-zA-Z])");
    private static final Pattern LATEX_FRAC =
            Pattern.compile("\\\\d?frac\\{([^{}]+)\\}\\{([^{}]+)\\}");
    private static final Pattern LATEX_SINGLE_EXP = Pattern.compile("\\^\\{([0-9a-zA-Z])\\}");

    private AnswerGrader() {
    }

    public static boolean isCorrect(String submittedAnswer, String correctAnswer) {
        if (submittedAnswer == null || correctAnswer == null) {
            return false;
        }
        String rawSub = submittedAnswer.trim();
        String rawCor = correctAnswer.trim();
        if (rawSub.isEmpty() || rawCor.isEmpty()) {
            return false;
        }
        if (rawSub.equals(rawCor)) {
            return true;
        }

        // 1) 객관식 원문자(①~⑤) 정답일 때 숫자(1~5 / 1번~5번) 입력 허용
        if (CIRCLED_CHOICES.contains(rawCor)) {
            return rawCor.equals(toCircledChoice(rawSub));
        }

        String normSub = normalize(rawSub);
        String normCor = normalize(rawCor);
        if (normSub.isEmpty() || normCor.isEmpty()) {
            return false;
        }
        if (normSub.equals(normCor)) {
            return true;
        }

        // 2) 수학적 동의어 (부정 / 불능)
        if (canonicalMeaning(normSub).equals(canonicalMeaning(normCor))) {
            return true;
        }

        // 3) 연립방정식 해 순서 무관 비교 (예: x=2, y=1 <-> y=1, x=2)
        if (normSub.contains(",") && normCor.contains(",")
                && normSub.contains("=") && normCor.contains("=")) {
            String sortedSub = sortCommaTokens(normSub);
            String sortedCor = sortCommaTokens(normCor);
            if (sortedSub.equals(sortedCor)) {
                return true;
            }
        }

        // 4) 단일 숫자 / 분수 수치 동치 (예: 0.5 <-> 1/2, 2.0 <-> 2)
        Double numSub = tryParseNumberOrFraction(normSub);
        Double numCor = tryParseNumberOrFraction(normCor);
        return numSub != null && numCor != null && Math.abs(numSub - numCor) < 1e-6;
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim()
                .replace("−", "-")
                .replace("－", "-")
                .replace("＝", "=")
                .replace("，", ",")
                .replace("＜", "<")
                .replace("＞", ">")
                .replace("≤", "<=")
                .replace("≥", ">=")
                .replace("≠", "!=")
                .replace("²", "^2")
                .replace("³", "^3")
                .replace("⁴", "^4")
                .replace("$", "")
                .replace("\\(", "")
                .replace("\\)", "")
                .replace("\\[", "")
                .replace("\\]", "");

        // \text{...}, \mathrm{...} 언래핑 및 LaTeX 공백/장식 명령 제거
        s = LATEX_TEXT_WRAPPER.matcher(s).replaceAll("$1");
        s = LATEX_SPACE_CMD.matcher(s).replaceAll("");

        // 부등호 · 수학 기호 · 각도(°) 표준화
        s = LATEX_LEQ.matcher(s).replaceAll("<=");
        s = LATEX_GEQ.matcher(s).replaceAll(">=");
        s = LATEX_NEQ.matcher(s).replaceAll("!=");
        s = LATEX_PM.matcher(s).replaceAll("±");
        s = LATEX_TIMES.matcher(s).replaceAll("×");
        s = LATEX_DIV.matcher(s).replaceAll("÷");
        s = LATEX_PI.matcher(s).replaceAll("π");
        s = LATEX_DEGREE.matcher(s).replaceAll("°");

        // \sqrt{...} / √... -> sqrt(...) 변환 (\frac{\sqrt{2}}{2} 호환을 위해 분수보다 선행)
        s = replaceSquareRoots(s);
        // \frac{a}{b} -> a/b 변환
        s = replaceLatexFractions(s);
        // 단일 문자 지수 ^{2} -> ^2
        s = LATEX_SINGLE_EXP.matcher(s).replaceAll("^$1");

        // 공백 제거 · 소문자화 · 문장 끝 마침표 제거
        s = s.replaceAll("\\s+", "").toLowerCase();
        while (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    private static String toCircledChoice(String raw) {
        String cleaned = raw.trim().replaceAll("[()번\\s]", "");
        return switch (cleaned) {
            case "1", "①" -> "①";
            case "2", "②" -> "②";
            case "3", "③" -> "③";
            case "4", "④" -> "④";
            case "5", "⑤" -> "⑤";
            default -> raw.trim();
        };
    }

    private static String replaceSquareRoots(String input) {
        String current = input;
        for (int i = 0; i < 3; i++) {
            Matcher matcher = LATEX_SQRT_BRACED.matcher(current);
            if (!matcher.find()) {
                break;
            }
            current = matcher.replaceAll("sqrt($1)");
        }
        current = LATEX_SQRT_PLAIN.matcher(current).replaceAll("sqrt($1)");
        current = UNICODE_SQRT_PAREN.matcher(current).replaceAll("sqrt($1)");
        current = UNICODE_SQRT_TOKEN.matcher(current).replaceAll("sqrt($1)");
        return current;
    }

    private static String replaceLatexFractions(String input) {
        String current = input;
        for (int i = 0; i < 3; i++) {
            Matcher matcher = LATEX_FRAC.matcher(current);
            if (!matcher.find()) {
                break;
            }
            current = matcher.replaceAll("$1/$2");
        }
        return current;
    }

    private static String canonicalMeaning(String normalized) {
        return switch (normalized) {
            case "부정", "해가무수히많다", "해는무수히많다", "무수히많다", "무수히많은해", "해가무수히많음" ->
                    "INFINITE_SOLUTIONS";
            case "불능", "해가없다", "해는없다", "해없음", "없다" ->
                    "NO_SOLUTION";
            default -> normalized;
        };
    }

    private static String sortCommaTokens(String s) {
        String[] parts = s.split(",");
        Arrays.sort(parts);
        return String.join(",", parts);
    }

    private static Double tryParseNumberOrFraction(String s) {
        try {
            if (s.contains("/")) {
                String[] parts = s.split("/");
                if (parts.length != 2) {
                    return null;
                }
                double numerator = Double.parseDouble(parts[0]);
                double denominator = Double.parseDouble(parts[1]);
                return denominator == 0.0 ? null : numerator / denominator;
            }
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}