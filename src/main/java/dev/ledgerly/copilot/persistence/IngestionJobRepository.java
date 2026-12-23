package dev.ledgerly.copilot.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IngestionJobRepository extends JpaRepository<IngestionJobEntity, UUID> {
    Optional<IngestionJobEntity> findByIdAndTenantId(UUID id, String tenantId);

    Optional<IngestionJobEntity> findByIdempotencyKey(String idempotencyKey);
}
