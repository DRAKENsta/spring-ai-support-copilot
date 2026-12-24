package dev.ledgerly.copilot.security;

public record AuthenticatedCaller(
        String subject,
        String username,
        String tenantId,
        Integer rateCapacity,
        String authMethod
) {
}
