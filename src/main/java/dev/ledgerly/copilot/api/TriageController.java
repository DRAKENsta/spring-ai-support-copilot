package dev.ledgerly.copilot.api;

import dev.ledgerly.copilot.api.dto.TriageRequest;
import dev.ledgerly.copilot.api.dto.TriageResponse;
import dev.ledgerly.copilot.security.CallerResolver;
import dev.ledgerly.copilot.triage.TriageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Ticket triage")
public class TriageController {

    private final TriageService triageService;
    private final CallerResolver callerResolver;

    public TriageController(TriageService triageService, CallerResolver callerResolver) {
        this.triageService = triageService;
        this.callerResolver = callerResolver;
    }

    @PostMapping("/triage")
    @Operation(summary = "Classify a support ticket and draft a grounded reply")
    public TriageResponse triage(@Valid @RequestBody TriageRequest body) {
        return triageService.triage(callerResolver.tenantId(), body);
    }
}
