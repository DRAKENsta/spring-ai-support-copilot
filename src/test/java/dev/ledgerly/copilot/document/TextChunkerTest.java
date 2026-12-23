package dev.ledgerly.copilot.document;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextChunkerTest {

    private final TextChunker chunker = new TextChunker();

    @Test
    void returnsEmptyForBlankText() {
        assertThat(chunker.chunk("  ", 100, 10)).isEmpty();
    }

    @Test
    void keepsShortTextAsSingleChunk() {
        assertThat(chunker.chunk("Refunds take 14 days.", 100, 10))
                .containsExactly("Refunds take 14 days.");
    }

    @Test
    void splitsLongTextWithOverlap() {
        String text = "Alpha paragraph one. ".repeat(40) + "\n\n" + "Beta paragraph two. ".repeat(40);
        List<String> chunks = chunker.chunk(text, 120, 20);
        assertThat(chunks.size()).isGreaterThan(1);
        assertThat(chunks.get(0).length()).isLessThanOrEqualTo(120);
        String joined = String.join("", chunks);
        assertThat(joined).contains("Alpha paragraph one.");
        assertThat(joined).contains("Beta paragraph two.");
    }

    @Test
    void rejectsInvalidOverlap() {
        assertThatThrownBy(() -> chunker.chunk("hello world", 10, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
