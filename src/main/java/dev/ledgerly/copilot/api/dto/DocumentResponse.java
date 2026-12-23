package dev.ledgerly.copilot.api.dto;

import java.time.Instant;
import java.util.UUID;

public record DocumentResponse(
        UUID id,
        String tenantId,
        String product,
        String title,
        String sourceFilename,
        String status,
        int currentVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
