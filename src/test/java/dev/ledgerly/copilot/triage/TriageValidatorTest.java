package dev.ledgerly.copilot.triage;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TriageValidatorTest {

    private final TriageValidator validator = new TriageValidator();

    @Test
    void acceptsWellFormedOutput() {
        TriageModelOutput output = new TriageModelOutput(
                "billing", "high", "negative", "billing_ops", "We are reviewing the duplicate charge.");
        assertThat(validator.isValid(output)).isTrue();
        assertThat(validator.normalize(output).category()).isEqualTo("BILLING");
    }

    @Test
    void rejectsUnknownEnums() {
        TriageModelOutput output = new TriageModelOutput(
                "FINANCE", "HIGH", "NEGATIVE", "BILLING_OPS", "reply");
        assertThat(validator.isValid(output)).isFalse();
    }

    @Test
    void fallbackClassifiesRefundTickets() {
        TriageModelOutput fallback = validator.fallback("Refund please", "I was charged twice on my invoice");
        assertThat(fallback.category()).isEqualTo("BILLING");
        assertThat(fallback.suggestedTeam()).isEqualTo("BILLING_OPS");
        assertThat(fallback.draftedReply()).isNotBlank();
    }
}
