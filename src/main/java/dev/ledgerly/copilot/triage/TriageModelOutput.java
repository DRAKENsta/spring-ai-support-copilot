package dev.ledgerly.copilot.triage;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TriageModelOutput(
        @JsonProperty(required = true, value = "category") String category,
        @JsonProperty(required = true, value = "priority") String priority,
        @JsonProperty(required = true, value = "sentiment") String sentiment,
        @JsonProperty(required = true, value = "suggestedTeam") String suggestedTeam,
        @JsonProperty(required = true, value = "draftedReply") String draftedReply
) {
}
