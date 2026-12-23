package dev.ledgerly.copilot.rag;

import dev.ledgerly.copilot.cache.CacheKeyFactory;
import dev.ledgerly.copilot.config.CopilotProperties;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RetrievalService {

    private final VectorStore vectorStore;
    private final CopilotProperties properties;
    private final CacheKeyFactory cacheKeyFactory;

    public RetrievalService(VectorStore vectorStore, CopilotProperties properties, CacheKeyFactory cacheKeyFactory) {
        this.vectorStore = vectorStore;
        this.properties = properties;
        this.cacheKeyFactory = cacheKeyFactory;
    }

    public RetrievalResult retrieve(String question, String tenantId, String product, Integer topK, Double threshold) {
        int k = topK == null ? properties.getRag().getTopK() : Math.min(Math.max(topK, 1), 20);
        double similarity = threshold == null ? properties.getRag().getSimilarityThreshold() : threshold;

        FilterExpressionBuilder b = new FilterExpressionBuilder();
        var filter = (product == null || product.isBlank())
                ? b.eq("tenantId", tenantId).build()
                : b.and(b.eq("tenantId", tenantId), b.eq("product", product)).build();

        SearchRequest request = SearchRequest.builder()
                .query(question)
                .topK(k)
                .similarityThreshold(similarity)
                .filterExpression(filter)
                .build();

        List<Document> hits = vectorStore.similaritySearch(request);
        List<RetrievedChunk> chunks = new ArrayList<>();
        for (Document hit : hits) {
            Map<String, Object> metadata = hit.getMetadata();
            chunks.add(new RetrievedChunk(
                    hit.getId(),
                    stringMeta(metadata, "documentId"),
                    stringMeta(metadata, "title"),
                    intMeta(metadata, "chunkIndex"),
                    hit.getText(),
                    hit.getScore() == null ? 0.0 : hit.getScore()
            ));
        }
        String joined = chunks.stream()
                .map(RetrievedChunk::chunkId)
                .collect(Collectors.joining(","));
        return new RetrievalResult(chunks, cacheKeyFactory.retrievalHash(joined));
    }

    public String buildContext(List<RetrievedChunk> chunks) {
        StringBuilder sb = new StringBuilder();
        int budget = properties.getRag().getMaxContextChars();
        for (RetrievedChunk chunk : chunks) {
            String block = "Source: %s (chunk %d)\n%s\n\n"
                    .formatted(chunk.title(), chunk.chunkIndex(), chunk.content());
            if (sb.length() + block.length() > budget) {
                break;
            }
            sb.append(block);
        }
        return sb.toString();
    }

    private String stringMeta(Map<String, Object> metadata, String key) {
        Object value = metadata == null ? null : metadata.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private int intMeta(Map<String, Object> metadata, String key) {
        Object value = metadata == null ? null : metadata.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return 0;
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public record RetrievalResult(List<RetrievedChunk> chunks, String contextHash) {
        public boolean isEmpty() {
            return chunks == null || chunks.isEmpty();
        }
    }
}
