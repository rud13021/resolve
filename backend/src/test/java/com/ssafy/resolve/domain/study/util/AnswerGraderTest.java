package com.ssafy.resolve.domain.study.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AnswerGraderTest {

    @Test
    @DisplayName("객관식 원문자 정답에 숫자·번 표기 입력을 정답으로 인정한다")
    void choiceNumberMapping() {
        assertThat(AnswerGrader.isCorrect("2", "②")).isTrue();
        assertThat(AnswerGrader.isCorrect("4번", "④")).isTrue();
        assertThat(AnswerGrader.isCorrect("3", "②")).isFalse();
    }

    @Test
    @DisplayName("부등호(≤, ≥, ≠)와 LaTeX 표기가 동일하게 채점된다")
    void inequalityNormalization() {
        assertThat(AnswerGrader.isCorrect("x≤2", "$x \\leq 2$")).isTrue();
        assertThat(AnswerGrader.isCorrect("x <= 2", "$x \\le 2$")).isTrue();
        assertThat(AnswerGrader.isCorrect("x≥-3", "$x \\geq -3$")).isTrue();
        assertThat(AnswerGrader.isCorrect("x≠0", "$x \\neq 0$")).isTrue();
        assertThat(AnswerGrader.isCorrect("x<2", "$x \\leq 2$")).isFalse();
    }

    @Test
    @DisplayName("제곱근(√), 분수 내 제곱근, 각도(°), π, ±, 거듭제곱을 LaTeX 정답과 일치시킨다")
    void sqrtDegreeAndSymbols() {
        assertThat(AnswerGrader.isCorrect("3√2", "$3\\sqrt{2}$")).isTrue();
        assertThat(AnswerGrader.isCorrect("√(x+1)", "$\\sqrt{x+1}$")).isTrue();
        assertThat(AnswerGrader.isCorrect("√2/2", "$\\frac{\\sqrt{2}}{2}$")).isTrue();
        assertThat(AnswerGrader.isCorrect("60°", "$60^{\\circ}$")).isTrue();
        assertThat(AnswerGrader.isCorrect("60°", "$60^\\circ$")).isTrue();
        assertThat(AnswerGrader.isCorrect("±3", "$\\pm 3$")).isTrue();
        assertThat(AnswerGrader.isCorrect("2π", "$2\\pi$")).isTrue();
        assertThat(AnswerGrader.isCorrect("x²+1", "$x^{2} + 1$")).isTrue();
        assertThat(AnswerGrader.isCorrect("3√3", "$3\\sqrt{2}$")).isFalse();
    }

    @Test
    @DisplayName("연립방정식 해 순서 무관, 분수/소수 수치 동치, 부정·불능 동의어를 인정한다")
    void equationsFractionsAndSynonyms() {
        assertThat(AnswerGrader.isCorrect("y=1, x=2", "$x=2, y=1$")).isTrue();
        assertThat(AnswerGrader.isCorrect("0.5", "$\\frac{1}{2}$")).isTrue();
        assertThat(AnswerGrader.isCorrect("부정", "해는 무수히 많다.")).isTrue();
        assertThat(AnswerGrader.isCorrect("불능", "해는 없다.")).isTrue();
    }
}