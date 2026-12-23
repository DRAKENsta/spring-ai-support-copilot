package dev.ledgerly.copilot.ingestion;

import dev.ledgerly.copilot.config.CopilotProperties;
import dev.ledgerly.copilot.document.DocumentParser;
import dev.ledgerly.copilot.document.TextChunker;
import dev.ledgerly.copilot.persistence.DocumentChunkEntity;
import dev.ledgerly.copilot.persistence.DocumentChunkRepository;
import dev.ledgerly.copilot.persistence.DocumentEntity;
import dev.ledgerly.copilot.persistence.DocumentRepository;
import dev.ledgerly.copilot.persistence.DocumentVersionEntity;
import dev.ledgerly.copilot.persistence.DocumentVersionRepository;
import dev.ledgerly.copilot.persistence.IngestionJobEntity;
import dev.ledgerly.copilot.persistence.IngestionJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class IngestionProcessor {

    private static final Logger log = LoggerFactory.getLogger(IngestionProcessor.class);

    private final IngestionJobRepository jobs;
    private final DocumentRepository documents;
    private final DocumentVersionRepository versions;
    private final DocumentChunkRepository chunks;
    private final DocumentParser parser;
    private final TextChunker chunker;
    private final VectorStore vectorStore;
    private final CopilotProperties properties;

    public IngestionProcessor(IngestionJobRepository jobs,
                              DocumentRepository documents,
                              DocumentVersionRepository versions,
                              DocumentChunkRepository chunks,
                              DocumentParser parser,
                              TextChunker chunker,
                              VectorStore vectorStore,
                              CopilotProperties properties) {
        this.jobs = jobs;
        this.documents = documents;
        this.versions = versions;
        this.chunks = chunks;
        this.parser = parser;
        this.chunker = chunker;
        this.vectorStore = vectorStore;
        this.properties = properties;
    }

    @Transactional
    public void process(IngestionJobMessage message) {
        IngestionJobEntity job = jobs.findById(message.jobId())
                .orElseThrow(() -> new IllegalStateException("Unknown job " + message.jobId()));
        if ("COMPLETED".equals(job.getStatus())) {
            log.info("Skipping already completed job {}", job.getId());
            return;
        }
        job.setAttemptCount(job.getAttemptCount() + 1);
        job.setStatus("PROCESSING");
        job.setUpdatedAt(Instant.now());
        jobs.save(job);

        DocumentEntity document = documents.findById(job.getDocumentId())
                .orElseThrow(() -> new IllegalStateException("Document missing"));
        if (document.getDeletedAt() != null) {
            job.setStatus("CANCELLED");
            job.setUpdatedAt(Instant.now());
            jobs.save(job);
            return;
        }
        DocumentVersionEntity version = versions.findById(job.getVersionId())
                .orElseThrow(() -> new IllegalStateException("Version missing"));

        DocumentParser.ParsedDocument parsed = parser.parse(
                document.getSourceFilename(), document.getContentType(), version.getRawBytes());
        version.setExtractedText(parsed.text());

        List<DocumentChunkEntity> previous = chunks.findByDocumentId(document.getId());
        if (!previous.isEmpty()) {
            vectorStore.delete(previous.stream().map(c -> c.getId().toString()).toList());
            chunks.deleteByDocumentId(document.getId());
        }

        List<String> pieces = chunker.chunk(parsed.text(),
                properties.getRag().getChunkSize(), properties.getRag().getChunkOverlap());
        List<Document> vectors = new ArrayList<>();
        Instant now = Instant.now();
        int index = 0;
        for (String piece : pieces) {
            UUID chunkId = UUID.randomUUID();
            DocumentChunkEntity entity = new DocumentChunkEntity();
            entity.setId(chunkId);
            entity.setDocumentId(document.getId());
            entity.setVersionId(version.getId());
            entity.setChunkIndex(index);
            entity.setContent(piece);
            entity.setTokenEstimate(Math.max(1, piece.length() / 4));
            entity.setCreatedAt(now);
            chunks.save(entity);

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("tenantId", document.getTenantId());
            metadata.put("product", document.getProduct());
            metadata.put("documentId", document.getId().toString());
            metadata.put("title", document.getTitle());
            metadata.put("chunkIndex", index);
            metadata.put("version", version.getVersion());
            metadata.put("filename", document.getSourceFilename());
            vectors.add(new Document(chunkId.toString(), piece, metadata));
            index++;
        }
        if (!vectors.isEmpty()) {
            vectorStore.add(vectors);
        }
        version.setChunkCount(pieces.size());
        versions.save(version);

        document.setStatus("INDEXED");
        document.setUpdatedAt(Instant.now());
        documents.save(document);

        job.setStatus("COMPLETED");
        job.setErrorMessage(null);
        job.setCompletedAt(Instant.now());
        job.setUpdatedAt(Instant.now());
        jobs.save(job);
        log.info("Indexed document {} version {} into {} chunks", document.getId(), version.getVersion(), pieces.size());
    }

    @Transactional
    public void markFailed(UUID jobId, String error) {
        jobs.findById(jobId).ifPresent(job -> {
            job.setStatus("FAILED");
            job.setErrorMessage(error);
            job.setUpdatedAt(Instant.now());
            jobs.save(job);
            documents.findById(job.getDocumentId()).ifPresent(document -> {
                document.setStatus("FAILED");
                document.setUpdatedAt(Instant.now());
                documents.save(document);
            });
        });
    }
}
