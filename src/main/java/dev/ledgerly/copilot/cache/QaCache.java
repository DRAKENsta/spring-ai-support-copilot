package dev.ledgerly.copilot.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.ledgerly.copilot.api.dto.QaResponse;
import dev.ledgerly.copilot.config.CopilotProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
public class QaCache {

    private static final Logger log = LoggerFactory.getLogger(QaCache.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final CopilotProperties properties;

    public QaCache(StringRedisTemplate redis, ObjectMapper objectMapper, CopilotProperties properties) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public Optional<QaResponse> get(String key) {
        if (!properties.getCache().isEnabled()) {
            return Optional.empty();
        }
        String json = redis.opsForValue().get(key);
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, QaResponse.class));
        } catch (JsonProcessingException e) {
            log.warn("Dropping corrupt cache entry {}", key);
            redis.delete(key);
            return Optional.empty();
        }
    }

    public void put(String key, QaResponse response) {
        if (!properties.getCache().isEnabled()) {
            return;
        }
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(response),
                    Duration.ofSeconds(properties.getCache().getTtlSeconds()));
        } catch (JsonProcessingException e) {
            log.warn("Failed to cache QA response", e);
        }
    }
}
