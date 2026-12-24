package dev.ledgerly.copilot.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.ledgerly.copilot.cache.CacheKeyFactory;
import dev.ledgerly.copilot.persistence.ApiKeyEntity;
import dev.ledgerly.copilot.persistence.ApiKeyRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Optional service-to-service path. Browser and k6 traffic use Bearer JWTs.
 * This filter runs only when no Bearer token is present and X-API-Key is supplied.
 */
@Component
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-Key";

    private final ApiKeyRepository apiKeyRepository;
    private final CacheKeyFactory cacheKeyFactory;
    private final ObjectMapper objectMapper;

    public ApiKeyAuthenticationFilter(ApiKeyRepository apiKeyRepository,
                                      CacheKeyFactory cacheKeyFactory,
                                      ObjectMapper objectMapper) {
        this.apiKeyRepository = apiKeyRepository;
        this.cacheKeyFactory = cacheKeyFactory;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            filterChain.doFilter(request, response);
            return;
        }
        String raw = request.getHeader(HEADER);
        if (raw == null || raw.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        Optional<ApiKeyEntity> match = apiKeyRepository.findByKeyHashAndEnabledTrue(cacheKeyFactory.sha256(raw.trim()));
        if (match.isEmpty()) {
            writeProblem(response, 401, "Invalid API key", "The supplied API key is not recognized.");
            return;
        }
        ApiKeyEntity key = match.get();
        ApiKeyPrincipal principal = new ApiKeyPrincipal(
                key.getId(), key.getName(), key.getTenantId(), key.getRateCapacity(), key.getRoles());
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                principal, "N/A", authorities(key.getRoles()));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        MDC.put("apiKeyId", key.getId().toString());
        MDC.put("tenantId", key.getTenantId());
        MDC.put("authMethod", "api-key");
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("apiKeyId");
            MDC.remove("tenantId");
            MDC.remove("authMethod");
        }
    }

    static List<SimpleGrantedAuthority> authorities(String roles) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        if (roles == null || roles.isBlank()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
            return authorities;
        }
        for (String role : roles.split(",")) {
            String normalized = role.trim().toLowerCase(Locale.ROOT);
            if (normalized.equals("agent") || normalized.equals("admin")) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + normalized.toUpperCase(Locale.ROOT)));
            }
        }
        if (authorities.isEmpty()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        return authorities;
    }

    private void writeProblem(HttpServletResponse response, int status, String title, String detail) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(org.springframework.http.HttpStatus.valueOf(status), detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://ledgerly.dev/problems/auth"));
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
