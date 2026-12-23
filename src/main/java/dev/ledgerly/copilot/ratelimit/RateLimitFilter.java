package dev.ledgerly.copilot.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.ledgerly.copilot.config.CopilotProperties;
import dev.ledgerly.copilot.metrics.CopilotMetrics;
import dev.ledgerly.copilot.security.ApiKeyAuthFilter;
import dev.ledgerly.copilot.security.ApiKeyPrincipal;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;

@Component
@Order(20)
public class RateLimitFilter extends OncePerRequestFilter {

    private final CopilotProperties properties;
    private final ProxyManager<String> proxyManager;
    private final CopilotMetrics metrics;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(CopilotProperties properties,
                           ProxyManager<String> proxyManager,
                           CopilotMetrics metrics,
                           ObjectMapper objectMapper) {
        this.properties = properties;
        this.proxyManager = proxyManager;
        this.metrics = metrics;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !properties.getRateLimit().isEnabled()
                || !path.startsWith("/api/")
                || request.getAttribute(ApiKeyAuthFilter.ATTR) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        ApiKeyPrincipal principal = (ApiKeyPrincipal) request.getAttribute(ApiKeyAuthFilter.ATTR);
        long capacity = principal.rateCapacity() != null
                ? principal.rateCapacity()
                : properties.getRateLimit().getCapacity();
        BucketConfiguration configuration = BucketConfiguration.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(capacity)
                        .refillGreedy(capacity, Duration.ofSeconds(properties.getRateLimit().getRefillPeriodSeconds()))
                        .build())
                .build();
        String key = "rl:" + principal.id();
        ConsumptionProbe probe = proxyManager.builder().build(key, () -> configuration).tryConsumeAndReturnRemaining(1);
        response.setHeader("X-RateLimit-Limit", String.valueOf(capacity));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(probe.getRemainingTokens(), 0)));
        if (!probe.isConsumed()) {
            metrics.rateLimited();
            long retryAfter = Math.max(1, probe.getNanosToWaitForRefill() / 1_000_000_000L);
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded for this API key.");
            problem.setTitle("Too Many Requests");
            problem.setType(URI.create("https://ledgerly.dev/problems/rate-limit"));
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(), problem);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
