package dev.ledgerly.copilot.api.dto;

import java.util.List;

public record QaResponse(
        String answer,
        boolean refused,
        String refusalReason,
        List<Citation> citations,
        boolean cached,
        String retrievalContextHash
) {
}
