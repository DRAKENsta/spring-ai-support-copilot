package dev.ledgerly.copilot.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record QaRequest(
        @NotBlank @Size(max = 2000) String question,
        @Size(max = 80) String product,
        Integer topK,
        Double similarityThreshold
) {
}
