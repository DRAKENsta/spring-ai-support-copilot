package dev.ledgerly.copilot.api;

import dev.ledgerly.copilot.api.dto.TriageRequest;
import dev.ledgerly.copilot.api.dto.TriageResponse;
import dev.ledgerly.copilot.security.ApiKeyAuthFilter;
import dev.ledgerly.copilot.security.ApiKeyPrincipal;
import dev.ledgerly.copilot.triage.TriageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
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

    public TriageController(TriageService triageService) {
        this.triageService = triageService;
    }

    @PostMapping("/triage")
    @Operation(summary = "Classify a support ticket and draft a grounded reply")
    public TriageResponse triage(HttpServletRequest request, @Valid @RequestBody TriageRequest body) {
        return triageService.triage(principal(request).tenantId(), body);
    }

    private ApiKeyPrincipal principal(HttpServletRequest request) {
        return (ApiKeyPrincipal) request.getAttribute(ApiKeyAuthFilter.ATTR);
    }
}
