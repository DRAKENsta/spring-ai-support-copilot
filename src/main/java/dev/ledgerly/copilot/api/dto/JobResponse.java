package dev.ledgerly.copilot.api.dto;

import java.time.Instant;
import java.util.UUID;

public record JobResponse(
        UUID id,
        UUID documentId,
        String status,
        int attemptCount,
        String errorMessage,
        Instant createdAt,
        Instant completedAt
) {
}
