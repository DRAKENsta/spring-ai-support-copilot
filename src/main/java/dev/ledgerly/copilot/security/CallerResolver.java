package dev.ledgerly.copilot.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class CallerResolver {

    public AuthenticatedCaller require() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            Jwt jwt = jwtAuth.getToken();
            String tenantId = jwt.getClaimAsString("tenant_id");
            if (tenantId == null || tenantId.isBlank()) {
                throw new AccessDeniedException("Access token is missing the tenant_id claim.");
            }
            String username = jwt.getClaimAsString("preferred_username");
            return new AuthenticatedCaller(
                    jwt.getSubject(),
                    username == null ? jwt.getSubject() : username,
                    tenantId,
                    intClaim(jwt, "rate_capacity"),
                    "jwt");
        }
        if (authentication != null && authentication.getPrincipal() instanceof ApiKeyPrincipal principal) {
            return new AuthenticatedCaller(
                    principal.id().toString(),
                    principal.name(),
                    principal.tenantId(),
                    principal.rateCapacity(),
                    "api-key");
        }
        throw new AccessDeniedException("No authenticated caller is present.");
    }

    public String tenantId() {
        return require().tenantId();
    }

    private Integer intClaim(Jwt jwt, String name) {
        Object value = jwt.getClaim(name);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
