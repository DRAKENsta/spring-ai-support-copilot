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
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.Optional;

@Component
@Order(10)
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    public static final String ATTR = "apiKeyPrincipal";
    public static final String HEADER = "X-API-Key";

    private final ApiKeyRepository apiKeyRepository;
    private final CacheKeyFactory cacheKeyFactory;
    private final ObjectMapper objectMapper;

    public ApiKeyAuthFilter(ApiKeyRepository apiKeyRepository,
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
                || path.startsWith("/v3/api-docs")
                || path.equals("/")
                || path.startsWith("/index.html")
                || path.startsWith("/assets")
                || path.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String raw = request.getHeader(HEADER);
        if (raw == null || raw.isBlank()) {
            writeProblem(response, 401, "Missing API key", "Send the X-API-Key header.");
            return;
        }
        Optional<ApiKeyEntity> match = apiKeyRepository.findByKeyHashAndEnabledTrue(cacheKeyFactory.sha256(raw.trim()));
        if (match.isEmpty()) {
            writeProblem(response, 401, "Invalid API key", "The supplied API key is not recognized.");
            return;
        }
        ApiKeyEntity key = match.get();
        ApiKeyPrincipal principal = new ApiKeyPrincipal(key.getId(), key.getName(), key.getTenantId(), key.getRateCapacity());
        request.setAttribute(ATTR, principal);
        MDC.put("apiKeyId", key.getId().toString());
        MDC.put("tenantId", key.getTenantId());
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("apiKeyId");
            MDC.remove("tenantId");
        }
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
