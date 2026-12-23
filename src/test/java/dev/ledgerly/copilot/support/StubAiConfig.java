package dev.ledgerly.copilot.support;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class StubAiConfig {

    @Bean
    @Primary
    ChatModel chatModel() {
        return new StubChatModel();
    }

    @Bean
    @Primary
    EmbeddingModel embeddingModel() {
        return new HashingEmbeddingModel(768);
    }
}
