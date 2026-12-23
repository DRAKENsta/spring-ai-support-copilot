package dev.ledgerly.copilot.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TriageRequest(
        @NotBlank @Size(max = 300) String subject,
        @NotBlank @Size(max = 8000) String body,
        @Size(max = 80) String product
) {
}
