package dev.ledgerly.copilot.api.dto;

import java.util.List;

public record TriageResponse(
        String category,
        String priority,
        String sentiment,
        String suggestedTeam,
        String draftedReply,
        boolean fallbackUsed,
        List<Citation> citations
) {
}
