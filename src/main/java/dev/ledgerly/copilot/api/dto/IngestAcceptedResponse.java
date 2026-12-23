package dev.ledgerly.copilot.api.dto;

import java.util.UUID;

public record IngestAcceptedResponse(
        UUID documentId,
        UUID jobId,
        int version,
        String status
) {
}
