package dev.ledgerly.copilot.rag;

public record RetrievedChunk(
        String chunkId,
        String documentId,
        String title,
        int chunkIndex,
        String content,
        double score
) {
}
