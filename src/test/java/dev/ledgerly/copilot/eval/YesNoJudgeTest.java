package dev.ledgerly.copilot.eval;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class YesNoJudgeTest {

    @Test
    void acceptsLeadingYesToken() {
        assertThat(YesNoJudge.parseYes("YES")).isTrue();
        assertThat(YesNoJudge.parseYes("Yes.")).isTrue();
        assertThat(YesNoJudge.parseYes("yes, the answer is supported")).isTrue();
    }

    @Test
    void rejectsNoAndBlank() {
        assertThat(YesNoJudge.parseYes("NO")).isFalse();
        assertThat(YesNoJudge.parseYes("No, the claim is unsupported")).isFalse();
        assertThat(YesNoJudge.parseYes("")).isFalse();
        assertThat(YesNoJudge.parseYes(null)).isFalse();
    }
}
