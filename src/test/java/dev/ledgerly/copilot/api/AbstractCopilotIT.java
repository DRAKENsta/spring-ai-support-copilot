package dev.ledgerly.copilot.api;

import dev.ledgerly.copilot.support.StubAiConfig;
import dev.ledgerly.copilot.support.TestJwtConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureObservability
@ActiveProfiles("test")
@Testcontainers
@Import({StubAiConfig.class, TestJwtConfig.class})
abstract class AbstractCopilotIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
            .withDatabaseName("copilot")
            .withUsername("copilot")
            .withPassword("copilot");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired
    TestRestTemplate rest;

    protected HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    protected HttpHeaders adminLedgerly() {
        return bearer(TestJwtConfig.token("admin", "ledgerly", 1000, "admin", "agent"));
    }

    protected HttpHeaders agentLedgerly() {
        return bearer(TestJwtConfig.token("agent", "ledgerly", 1000, "agent"));
    }

    protected HttpHeaders adminAcme() {
        return bearer(TestJwtConfig.token("admin-acme", "acme", 1000, "admin", "agent"));
    }

    protected HttpHeaders agentAcme() {
        return bearer(TestJwtConfig.token("agent-acme", "acme", 1000, "agent"));
    }

    protected HttpHeaders apiKey(String key) {
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-API-Key", key);
        return headers;
    }
}
