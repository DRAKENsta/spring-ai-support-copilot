package dev.ledgerly.copilot.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.ledgerly.copilot.support.StubAiConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
@Import(StubAiConfig.class)
class SupportCopilotIT {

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

    @Autowired
    ObjectMapper mapper;

    @Test
    void rejectsMissingApiKey() {
        ResponseEntity<String> response = rest.postForEntity("/api/v1/qa",
                "{\"question\":\"hello\"}", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void ingestAskTriageAndCache() throws Exception {
        HttpHeaders headers = apiHeaders();
        String markdown = """
                # Refunds
                The first-subscription refund window is 14 days.
                Duplicate charges must be reported within 60 days.
                """;
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(markdown.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "refunds-and-credits.md";
            }
        });
        body.add("title", "refunds-and-credits.md");
        body.add("product", "billing");
        HttpHeaders uploadHeaders = apiHeaders();
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<String> accepted = rest.postForEntity("/api/v1/documents",
                new HttpEntity<>(body, uploadHeaders), String.class);
        assertThat(accepted.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        JsonNode ingest = mapper.readTree(accepted.getBody());
        String jobId = ingest.path("jobId").asText();

        await().atMost(Duration.ofSeconds(40)).untilAsserted(() -> {
            ResponseEntity<String> job = rest.exchange("/api/v1/ingestion-jobs/" + jobId,
                    HttpMethod.GET, new HttpEntity<>(headers), String.class);
            assertThat(job.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(mapper.readTree(job.getBody()).path("status").asText()).isEqualTo("COMPLETED");
        });

        HttpHeaders jsonHeaders = apiHeaders();
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> qa = rest.postForEntity("/api/v1/qa",
                new HttpEntity<>("{\"question\":\"What is the first-subscription refund window?\",\"product\":\"billing\"}", jsonHeaders),
                String.class);
        assertThat(qa.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode qaBody = mapper.readTree(qa.getBody());
        assertThat(qaBody.path("refused").asBoolean()).isFalse();
        assertThat(qaBody.path("answer").asText()).contains("14");
        assertThat(qaBody.path("citations").isArray()).isTrue();

        ResponseEntity<String> qaCached = rest.postForEntity("/api/v1/qa",
                new HttpEntity<>("{\"question\":\"What is the first-subscription refund window?\",\"product\":\"billing\"}", jsonHeaders),
                String.class);
        assertThat(mapper.readTree(qaCached.getBody()).path("cached").asBoolean()).isTrue();

        ResponseEntity<String> triage = rest.postForEntity("/api/v1/triage",
                new HttpEntity<>("{\"subject\":\"Duplicate charge\",\"body\":\"I was billed twice on my invoice, please refund.\",\"product\":\"billing\"}", jsonHeaders),
                String.class);
        assertThat(triage.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode triageBody = mapper.readTree(triage.getBody());
        assertThat(triageBody.path("category").asText()).isEqualTo("BILLING");
        assertThat(triageBody.path("suggestedTeam").asText()).isEqualTo("BILLING_OPS");
    }

    @Test
    void healthIsPublic() {
        ResponseEntity<String> health = rest.getForEntity("/actuator/health", String.class);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private HttpHeaders apiHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-API-Key", "demo-key-ledgerly");
        return headers;
    }
}
