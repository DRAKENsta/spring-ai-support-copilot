package dev.ledgerly.copilot.document;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Recursive character splitter with overlap. Prefers paragraph, then sentence,
 * then word boundaries so citations stay readable.
 */
@Component
public class TextChunker {

    public List<String> chunk(String text, int chunkSize, int overlap) {
        if (text == null) {
            return List.of();
        }
        String normalized = text.replace("\r\n", "\n").trim();
        if (normalized.isEmpty()) {
            return List.of();
        }
        if (chunkSize <= 0) {
            throw new IllegalArgumentException("chunkSize must be positive");
        }
        if (overlap < 0 || overlap >= chunkSize) {
            throw new IllegalArgumentException("overlap must be >= 0 and < chunkSize");
        }
        if (normalized.length() <= chunkSize) {
            return List.of(normalized);
        }

        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(start + chunkSize, normalized.length());
            if (end < normalized.length()) {
                end = findBreak(normalized, start, end);
            }
            String piece = normalized.substring(start, end).trim();
            if (!piece.isEmpty()) {
                chunks.add(piece);
            }
            if (end >= normalized.length()) {
                break;
            }
            int next = Math.max(end - overlap, start + 1);
            start = next;
        }
        return chunks;
    }

    private int findBreak(String text, int start, int end) {
        int paragraph = text.lastIndexOf("\n\n", end);
        if (paragraph > start + (end - start) / 3) {
            return paragraph;
        }
        int newline = text.lastIndexOf('\n', end);
        if (newline > start + (end - start) / 3) {
            return newline;
        }
        int sentence = Math.max(text.lastIndexOf(". ", end), text.lastIndexOf("? ", end));
        sentence = Math.max(sentence, text.lastIndexOf("! ", end));
        if (sentence > start + (end - start) / 3) {
            return sentence + 1;
        }
        int space = text.lastIndexOf(' ', end);
        if (space > start) {
            return space;
        }
        return end;
    }
}
