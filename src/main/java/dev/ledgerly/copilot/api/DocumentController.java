package dev.ledgerly.copilot.api;

import dev.ledgerly.copilot.api.dto.DocumentResponse;
import dev.ledgerly.copilot.api.dto.IngestAcceptedResponse;
import dev.ledgerly.copilot.api.dto.JobResponse;
import dev.ledgerly.copilot.document.DocumentService;
import dev.ledgerly.copilot.security.CallerResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Documents")
public class DocumentController {

    private final DocumentService documentService;
    private final CallerResolver callerResolver;

    public DocumentController(DocumentService documentService, CallerResolver callerResolver) {
        this.documentService = documentService;
        this.callerResolver = callerResolver;
    }

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Upload a document and enqueue asynchronous ingestion")
    public IngestAcceptedResponse upload(@RequestParam("file") MultipartFile file,
                                         @RequestParam(value = "title", required = false) String title,
                                         @RequestParam(value = "product", defaultValue = "billing") String product) {
        return documentService.ingest(callerResolver.tenantId(), product, title, file);
    }

    @GetMapping("/documents")
    public List<DocumentResponse> list() {
        return documentService.list(callerResolver.tenantId());
    }

    @GetMapping("/documents/{id}")
    public DocumentResponse get(@PathVariable UUID id) {
        return documentService.get(callerResolver.tenantId(), id);
    }

    @PostMapping("/documents/{id}/reindex")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public IngestAcceptedResponse reindex(@PathVariable UUID id) {
        return documentService.reindex(callerResolver.tenantId(), id);
    }

    @DeleteMapping("/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        documentService.delete(callerResolver.tenantId(), id);
    }

    @GetMapping("/ingestion-jobs/{id}")
    public JobResponse job(@PathVariable UUID id) {
        return documentService.getJob(callerResolver.tenantId(), id);
    }
}
