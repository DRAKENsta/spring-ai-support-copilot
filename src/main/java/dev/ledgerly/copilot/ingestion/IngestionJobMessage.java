package dev.ledgerly.copilot.ingestion;

import java.util.UUID;

public record IngestionJobMessage(UUID jobId, UUID documentId, UUID versionId, String tenantId) {
}
