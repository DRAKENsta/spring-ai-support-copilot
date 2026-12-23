package dev.ledgerly.copilot.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DocumentVersionRepository extends JpaRepository<DocumentVersionEntity, UUID> {
    Optional<DocumentVersionEntity> findByDocumentIdAndVersion(UUID documentId, int version);
}
