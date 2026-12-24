package dev.ledgerly.copilot.security;

import java.util.UUID;

public record ApiKeyPrincipal(UUID id, String name, String tenantId, Integer rateCapacity, String roles) {
}
