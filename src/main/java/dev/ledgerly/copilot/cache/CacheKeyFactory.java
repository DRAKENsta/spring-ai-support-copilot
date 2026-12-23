package dev.ledgerly.copilot.cache;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

@Component
public class CacheKeyFactory {

    public String normalizeQuestion(String question) {
        if (question == null) {
            return "";
        }
        return question.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    public String qaKey(String tenantId, String product, String question, String retrievalContextHash) {
        String material = String.join("|",
                nullToEmpty(tenantId),
                nullToEmpty(product),
                normalizeQuestion(question),
                nullToEmpty(retrievalContextHash));
        return "qa:" + sha256(material);
    }

    public String retrievalHash(String joinedChunkIdsAndScores) {
        return sha256(nullToEmpty(joinedChunkIdsAndScores));
    }

    public String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
