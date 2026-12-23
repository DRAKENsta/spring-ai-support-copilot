package dev.ledgerly.copilot.metrics;

import dev.ledgerly.copilot.config.CopilotProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class CopilotMetrics {

    private final MeterRegistry registry;
    private final CopilotProperties properties;
    private final Counter cacheHits;
    private final Counter cacheMisses;
    private final Counter rateLimited;
    private final Counter refusals;
    private final Counter injectionFlags;
    private final Counter triageFallbacks;

    public CopilotMetrics(MeterRegistry registry, CopilotProperties properties) {
        this.registry = registry;
        this.properties = properties;
        this.cacheHits = Counter.builder("copilot.cache.requests").tag("result", "hit").register(registry);
        this.cacheMisses = Counter.builder("copilot.cache.requests").tag("result", "miss").register(registry);
        this.rateLimited = Counter.builder("copilot.ratelimit.rejected").register(registry);
        this.refusals = Counter.builder("copilot.qa.refusals").register(registry);
        this.injectionFlags = Counter.builder("copilot.prompt.injection.flagged").register(registry);
        this.triageFallbacks = Counter.builder("copilot.triage.fallbacks").register(registry);
    }

    public void cacheHit() {
        cacheHits.increment();
    }

    public void cacheMiss() {
        cacheMisses.increment();
    }

    public void rateLimited() {
        rateLimited.increment();
    }

    public void refusal() {
        refusals.increment();
    }

    public void injectionFlagged() {
        injectionFlags.increment();
    }

    public void triageFallback() {
        triageFallbacks.increment();
    }

    public void recordModelLatency(String operation, Duration duration) {
        Timer.builder("copilot.model.latency")
                .tag("operation", operation)
                .publishPercentileHistogram()
                .register(registry)
                .record(duration);
    }

    public void recordTokens(String operation, long promptTokens, long completionTokens) {
        if (promptTokens > 0) {
            registry.counter("copilot.model.tokens", "operation", operation, "type", "prompt").increment(promptTokens);
        }
        if (completionTokens > 0) {
            registry.counter("copilot.model.tokens", "operation", operation, "type", "completion").increment(completionTokens);
        }
        double cost = (promptTokens / 1000.0) * properties.getModel().getInputTokenPricePer1k()
                + (completionTokens / 1000.0) * properties.getModel().getOutputTokenPricePer1k();
        if (cost > 0) {
            registry.counter("copilot.model.cost.usd", "operation", operation).increment(cost);
        }
    }
}
