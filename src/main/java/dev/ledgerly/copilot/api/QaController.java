package dev.ledgerly.copilot.api;

import dev.ledgerly.copilot.api.dto.QaRequest;
import dev.ledgerly.copilot.api.dto.QaResponse;
import dev.ledgerly.copilot.rag.QaService;
import dev.ledgerly.copilot.security.CallerResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Knowledge-base Q&A")
public class QaController {

    private final QaService qaService;
    private final CallerResolver callerResolver;

    public QaController(QaService qaService, CallerResolver callerResolver) {
        this.qaService = qaService;
        this.callerResolver = callerResolver;
    }

    @PostMapping("/qa")
    @Operation(summary = "Answer a question from the tenant knowledge base")
    public QaResponse ask(@Valid @RequestBody QaRequest body) {
        return qaService.answer(callerResolver.tenantId(), body);
    }

    @PostMapping(value = "/qa/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Stream a grounded answer as server-sent events")
    public Flux<ServerSentEvent<String>> stream(@Valid @RequestBody QaRequest body) {
        return qaService.stream(callerResolver.tenantId(), body);
    }
}
