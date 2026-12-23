package dev.ledgerly.copilot.api.dto;

public record Citation(
        String documentId,
        String title,
        String chunkId,
        int chunkIndex,
        double score,
        String excerpt
) {
}
