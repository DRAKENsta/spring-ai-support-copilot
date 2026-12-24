package dev.ledgerly.copilot.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.ledgerly.copilot.config.CopilotProperties;
import dev.ledgerly.copilot.metrics.CopilotMetrics;
import dev.ledgerly.copilot.security.AuthenticatedCaller;
import dev.ledgerly.copilot.security.CallerResolver;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final CopilotProperties properties;
    private final ProxyManager<String> proxyManager;
    private final CopilotMetrics metrics;
    private final ObjectMapper objectMapper;
    private final CallerResolver callerResolver;

    public RateLimitFilter(CopilotProperties properties,
                           ProxyManager<String> proxyManager,
                           CopilotMetrics metrics,
                           ObjectMapper objectMapper,
                           CallerResolver callerResolver) {
        this.properties = properties;
        this.proxyManager = proxyManager;
        this.metrics = metrics;
        this.objectMapper = objectMapper;
        this.callerResolver = callerResolver;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.getRateLimit().isEnabled() || !request.getRequestURI().startsWith("/api/")) {
            return true;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        AuthenticatedCaller caller;
        try {
            caller = callerResolver.require();
        } catch (RuntimeException ex) {
            filterChain.doFilter(request, response);
            return;
        }
        long capacity = caller.rateCapacity() != null
                ? caller.rateCapacity()
                : properties.getRateLimit().getCapacity();
        BucketConfiguration configuration = BucketConfiguration.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(capacity)
                        .refillGreedy(capacity, Duration.ofSeconds(properties.getRateLimit().getRefillPeriodSeconds()))
                        .build())
                .build();
        String key = "rl:" + caller.authMethod() + ":" + caller.tenantId() + ":" + caller.subject();
        ConsumptionProbe probe = proxyManager.builder().build(key, () -> configuration).tryConsumeAndReturnRemaining(1);
        response.setHeader("X-RateLimit-Limit", String.valueOf(capacity));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(Math.max(probe.getRemainingTokens(), 0)));
        if (!probe.isConsumed()) {
            metrics.rateLimited();
            long retryAfter = Math.max(1, probe.getNanosToWaitForRefill() / 1_000_000_000L);
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded for this caller.");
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
