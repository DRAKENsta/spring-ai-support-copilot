package dev.ledgerly.copilot.cache;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CacheKeyFactoryTest {

    private final CacheKeyFactory factory = new CacheKeyFactory();

    @Test
    void normalizesPunctuationAndCase() {
        assertThat(factory.normalizeQuestion("How MUCH is Growth??"))
                .isEqualTo("how much is growth");
    }

    @Test
    void sameNormalizedQuestionAndContextProduceSameKey() {
        String a = factory.qaKey("ledgerly", "billing", "Refund window?", "abc");
        String b = factory.qaKey("ledgerly", "billing", "refund window", "abc");
        assertThat(a).isEqualTo(b);
    }

    @Test
    void differentRetrievalContextChangesKey() {
        String a = factory.qaKey("ledgerly", "billing", "refund window", "ctx-1");
        String b = factory.qaKey("ledgerly", "billing", "refund window", "ctx-2");
        assertThat(a).isNotEqualTo(b);
    }
}
