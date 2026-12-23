package dev.ledgerly.copilot.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<DocumentEntity, UUID> {
    List<DocumentEntity> findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(String tenantId);

    Optional<DocumentEntity> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, String tenantId);

    long countByTenantIdAndDeletedAtIsNull(String tenantId);
}
