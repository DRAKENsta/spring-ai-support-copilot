package dev.ledgerly.copilot.api;

import dev.ledgerly.copilot.security.AuthenticatedCaller;
import dev.ledgerly.copilot.security.CallerResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Session")
public class MeController {

    private final CallerResolver callerResolver;

    public MeController(CallerResolver callerResolver) {
        this.callerResolver = callerResolver;
    }

    @GetMapping("/me")
    @Operation(summary = "Return the authenticated caller, tenant, and roles")
    public MeResponse me() {
        AuthenticatedCaller caller = callerResolver.require();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(role -> role.startsWith("ROLE_"))
                .map(role -> role.substring("ROLE_".length()))
                .toList();
        return new MeResponse(caller.subject(), caller.username(), caller.tenantId(), roles, caller.authMethod());
    }

    public record MeResponse(String subject, String username, String tenantId, List<String> roles, String authMethod) {
    }
}
