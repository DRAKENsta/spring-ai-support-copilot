package dev.ledgerly.copilot.model;

import dev.ledgerly.copilot.metrics.CopilotMetrics;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

@Component
public class ModelGateway {

    private final ChatClient chatClient;
    private final EmbeddingModel embeddingModel;
    private final CopilotMetrics metrics;
    private final CircuitBreaker chatBreaker;
    private final CircuitBreaker embeddingBreaker;
    private final Retry chatRetry;
    private final Retry embeddingRetry;
    private final TimeLimiter chatTimeLimiter;
    private final TimeLimiter embeddingTimeLimiter;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public ModelGateway(ChatModel chatModel,
                        EmbeddingModel embeddingModel,
                        CopilotMetrics metrics,
                        CircuitBreakerRegistry circuitBreakerRegistry,
                        RetryRegistry retryRegistry,
                        TimeLimiterRegistry timeLimiterRegistry) {
        this.chatClient = ChatClient.builder(chatModel).build();
        this.embeddingModel = embeddingModel;
        this.metrics = metrics;
        this.chatBreaker = circuitBreakerRegistry.circuitBreaker("chatModel");
        this.embeddingBreaker = circuitBreakerRegistry.circuitBreaker("embeddingModel");
        this.chatRetry = retryRegistry.retry("chatModel");
        this.embeddingRetry = retryRegistry.retry("embeddingModel");
        this.chatTimeLimiter = timeLimiterRegistry.timeLimiter("chatModel");
        this.embeddingTimeLimiter = timeLimiterRegistry.timeLimiter("embeddingModel");
    }

    public ChatClient chatClient() {
        return chatClient;
    }

    public ChatResponse complete(String operation, String system, String user) {
        Instant start = Instant.now();
        try {
            ChatResponse response = decorateChat(() -> chatClient.prompt()
                    .system(system)
                    .user(user)
                    .call()
                    .chatResponse());
            recordUsage(operation, response);
            return response;
        } finally {
            metrics.recordModelLatency(operation, Duration.between(start, Instant.now()));
        }
    }

    public Flux<String> stream(String operation, String system, String user) {
        Instant start = Instant.now();
        return chatClient.prompt()
                .system(system)
                .user(user)
                .stream()
                .content()
                .doFinally(signal -> metrics.recordModelLatency(operation, Duration.between(start, Instant.now())));
    }

    public float[] embed(String text) {
        Instant start = Instant.now();
        try {
            return decorateEmbedding(() -> embeddingModel.embed(text));
        } finally {
            metrics.recordModelLatency("embed", Duration.between(start, Instant.now()));
        }
    }

    public List<float[]> embed(List<String> texts) {
        Instant start = Instant.now();
        try {
            return decorateEmbedding(() -> embeddingModel.embed(texts));
        } finally {
            metrics.recordModelLatency("embed_batch", Duration.between(start, Instant.now()));
        }
    }

    private ChatResponse decorateChat(Supplier<ChatResponse> supplier) {
        Supplier<ChatResponse> decorated = CircuitBreaker.decorateSupplier(chatBreaker,
                Retry.decorateSupplier(chatRetry, supplier));
        try {
            return chatTimeLimiter.executeFutureSupplier(() -> CompletableFuture.supplyAsync(decorated, executor));
        } catch (Exception e) {
            throw new ModelCallException("Chat model call failed", e);
        }
    }

    private <T> T decorateEmbedding(Supplier<T> supplier) {
        Supplier<T> decorated = CircuitBreaker.decorateSupplier(embeddingBreaker,
                Retry.decorateSupplier(embeddingRetry, supplier));
        try {
            return embeddingTimeLimiter.executeFutureSupplier(() -> CompletableFuture.supplyAsync(decorated, executor));
        } catch (Exception e) {
            throw new ModelCallException("Embedding model call failed", e);
        }
    }

    private void recordUsage(String operation, ChatResponse response) {
        if (response == null || response.getMetadata() == null) {
            return;
        }
        Usage usage = response.getMetadata().getUsage();
        if (usage == null) {
            return;
        }
        long prompt = usage.getPromptTokens() == null ? 0 : usage.getPromptTokens();
        long completion = usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens();
        metrics.recordTokens(operation, prompt, completion);
    }
}
