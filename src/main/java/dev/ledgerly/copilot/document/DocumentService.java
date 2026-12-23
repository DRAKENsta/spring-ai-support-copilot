package dev.ledgerly.copilot.document;

import dev.ledgerly.copilot.api.dto.DocumentResponse;
import dev.ledgerly.copilot.api.dto.IngestAcceptedResponse;
import dev.ledgerly.copilot.api.dto.JobResponse;
import dev.ledgerly.copilot.cache.CacheKeyFactory;
import dev.ledgerly.copilot.config.CopilotProperties;
import dev.ledgerly.copilot.ingestion.IngestionJobMessage;
import dev.ledgerly.copilot.persistence.DocumentChunkEntity;
import dev.ledgerly.copilot.persistence.DocumentChunkRepository;
import dev.ledgerly.copilot.persistence.DocumentEntity;
import dev.ledgerly.copilot.persistence.DocumentRepository;
import dev.ledgerly.copilot.persistence.DocumentVersionEntity;
import dev.ledgerly.copilot.persistence.DocumentVersionRepository;
import dev.ledgerly.copilot.persistence.IngestionJobEntity;
import dev.ledgerly.copilot.persistence.IngestionJobRepository;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DocumentService {

    private final DocumentRepository documents;
    private final DocumentVersionRepository versions;
    private final DocumentChunkRepository chunks;
    private final IngestionJobRepository jobs;
    private final DocumentParser parser;
    private final CacheKeyFactory hashes;
    private final CopilotProperties properties;
    private final KafkaTemplate<String, IngestionJobMessage> kafkaTemplate;
    private final VectorStore vectorStore;

    public DocumentService(DocumentRepository documents,
                           DocumentVersionRepository versions,
                           DocumentChunkRepository chunks,
                           IngestionJobRepository jobs,
                           DocumentParser parser,
                           CacheKeyFactory hashes,
                           CopilotProperties properties,
                           KafkaTemplate<String, IngestionJobMessage> kafkaTemplate,
                           VectorStore vectorStore) {
        this.documents = documents;
        this.versions = versions;
        this.chunks = chunks;
        this.jobs = jobs;
        this.parser = parser;
        this.hashes = hashes;
        this.properties = properties;
        this.kafkaTemplate = kafkaTemplate;
        this.vectorStore = vectorStore;
    }

    @Transactional
    public IngestAcceptedResponse ingest(String tenantId, String product, String title, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("file is required");
        }
        try {
            return ingestBytes(tenantId, product, title,
                    file.getOriginalFilename() == null ? "upload.txt" : file.getOriginalFilename(),
                    file.getContentType(), file.getBytes());
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read upload", e);
        }
    }

    @Transactional
    public IngestAcceptedResponse ingestBytes(String tenantId, String product, String title,
                                              String filename, String contentType, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("file is required");
        }
        if (bytes.length > properties.getLimits().getMaxUploadBytes()) {
            throw new IllegalArgumentException("file exceeds maximum size of " + properties.getLimits().getMaxUploadBytes() + " bytes");
        }
        if (!parser.isAllowed(filename)) {
            throw new IllegalArgumentException("Unsupported file type. Allowed: PDF, Markdown, HTML, TXT.");
        }
        if (documents.countByTenantIdAndDeletedAtIsNull(tenantId) >= properties.getLimits().getMaxDocumentsPerTenant()) {
            throw new IllegalArgumentException("Tenant document limit reached");
        }

        Instant now = Instant.now();
        DocumentEntity document = new DocumentEntity();
        document.setId(UUID.randomUUID());
        document.setTenantId(tenantId);
        document.setProduct(product == null || product.isBlank() ? "billing" : product);
        document.setTitle(title == null || title.isBlank() ? filename : title);
        document.setSourceFilename(filename);
        document.setContentType(contentType == null ? "application/octet-stream" : contentType);
        document.setStatus("PENDING");
        document.setCurrentVersion(1);
        document.setCreatedAt(now);
        document.setUpdatedAt(now);
        documents.save(document);

        DocumentVersionEntity version = newVersion(document.getId(), 1, bytes);
        versions.save(version);

        IngestionJobEntity job = newJob(document, version);
        jobs.save(job);
        publish(job);
        return new IngestAcceptedResponse(document.getId(), job.getId(), 1, job.getStatus());
    }

    @Transactional
    public IngestAcceptedResponse reindex(String tenantId, UUID documentId) {
        DocumentEntity document = documents.findByIdAndTenantIdAndDeletedAtIsNull(documentId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        DocumentVersionEntity current = versions.findByDocumentIdAndVersion(documentId, document.getCurrentVersion())
                .orElseThrow(() -> new IllegalStateException("Current version missing"));
        int next = document.getCurrentVersion() + 1;
        DocumentVersionEntity version = newVersion(documentId, next, current.getRawBytes());
        versions.save(version);
        document.setCurrentVersion(next);
        document.setStatus("PENDING");
        document.setUpdatedAt(Instant.now());
        documents.save(document);
        IngestionJobEntity job = newJob(document, version);
        jobs.save(job);
        publish(job);
        return new IngestAcceptedResponse(document.getId(), job.getId(), next, job.getStatus());
    }

    @Transactional
    public void delete(String tenantId, UUID documentId) {
        DocumentEntity document = documents.findByIdAndTenantIdAndDeletedAtIsNull(documentId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        List<String> ids = chunks.findByDocumentId(documentId).stream()
                .map(chunk -> chunk.getId().toString())
                .toList();
        if (!ids.isEmpty()) {
            vectorStore.delete(ids);
        }
        chunks.deleteByDocumentId(documentId);
        document.setDeletedAt(Instant.now());
        document.setStatus("DELETED");
        document.setUpdatedAt(Instant.now());
        documents.save(document);
    }

    public List<DocumentResponse> list(String tenantId) {
        return documents.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId).stream()
                .map(this::toResponse)
                .toList();
    }

    public DocumentResponse get(String tenantId, UUID id) {
        return documents.findByIdAndTenantIdAndDeletedAtIsNull(id, tenantId)
                .map(this::toResponse)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
    }

    public JobResponse getJob(String tenantId, UUID jobId) {
        IngestionJobEntity job = jobs.findByIdAndTenantId(jobId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found"));
        return new JobResponse(job.getId(), job.getDocumentId(), job.getStatus(), job.getAttemptCount(),
                job.getErrorMessage(), job.getCreatedAt(), job.getCompletedAt());
    }

    private DocumentVersionEntity newVersion(UUID documentId, int versionNumber, byte[] bytes) {
        DocumentVersionEntity version = new DocumentVersionEntity();
        version.setId(UUID.randomUUID());
        version.setDocumentId(documentId);
        version.setVersion(versionNumber);
        version.setContentSha256(hashes.sha256(java.util.HexFormat.of().formatHex(bytes)));
        version.setRawBytes(bytes);
        version.setChunkCount(0);
        version.setCreatedAt(Instant.now());
        return version;
    }

    private IngestionJobEntity newJob(DocumentEntity document, DocumentVersionEntity version) {
        IngestionJobEntity job = new IngestionJobEntity();
        job.setId(UUID.randomUUID());
        job.setDocumentId(document.getId());
        job.setVersionId(version.getId());
        job.setTenantId(document.getTenantId());
        job.setStatus("QUEUED");
        job.setAttemptCount(0);
        job.setIdempotencyKey(document.getId() + ":" + version.getVersion() + ":" + version.getContentSha256());
        job.setCreatedAt(Instant.now());
        job.setUpdatedAt(Instant.now());
        return job;
    }

    private void publish(IngestionJobEntity job) {
        IngestionJobMessage message = new IngestionJobMessage(
                job.getId(), job.getDocumentId(), job.getVersionId(), job.getTenantId());
        String key = job.getId().toString();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    kafkaTemplate.send(properties.getKafka().getIngestionTopic(), key, message);
                }
            });
        } else {
            kafkaTemplate.send(properties.getKafka().getIngestionTopic(), key, message);
        }
    }

    private DocumentResponse toResponse(DocumentEntity document) {
        return new DocumentResponse(document.getId(), document.getTenantId(), document.getProduct(), document.getTitle(),
                document.getSourceFilename(), document.getStatus(), document.getCurrentVersion(),
                document.getCreatedAt(), document.getUpdatedAt());
    }
}
