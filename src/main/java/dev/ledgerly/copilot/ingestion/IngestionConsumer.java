package dev.ledgerly.copilot.ingestion;

import dev.ledgerly.copilot.config.CopilotProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class IngestionConsumer {

    private static final Logger log = LoggerFactory.getLogger(IngestionConsumer.class);
    private static final int MAX_ATTEMPTS = 3;

    private final IngestionProcessor processor;
    private final KafkaTemplate<String, IngestionJobMessage> kafkaTemplate;
    private final CopilotProperties properties;

    public IngestionConsumer(IngestionProcessor processor,
                             KafkaTemplate<String, IngestionJobMessage> kafkaTemplate,
                             CopilotProperties properties) {
        this.processor = processor;
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
    }

    @KafkaListener(topics = "${copilot.kafka.ingestion-topic}", groupId = "${copilot.kafka.consumer-group}")
    public void onMessage(IngestionJobMessage message) {
        Exception last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                processor.process(message);
                return;
            } catch (Exception e) {
                last = e;
                log.warn("Ingestion attempt {}/{} failed for job {}: {}",
                        attempt, MAX_ATTEMPTS, message.jobId(), e.getMessage());
            }
        }
        log.error("Ingestion exhausted retries for job {}", message.jobId(), last);
        processor.markFailed(message.jobId(), last == null ? "unknown error" : last.getMessage());
        kafkaTemplate.send(properties.getKafka().getIngestionDlt(), message.jobId().toString(), message);
    }

    @KafkaListener(topics = "${copilot.kafka.ingestion-dlt}", groupId = "${copilot.kafka.consumer-group}-dlt")
    public void onDeadLetter(IngestionJobMessage message) {
        log.error("Dead-lettered ingestion job {} for document {}", message.jobId(), message.documentId());
    }
}
