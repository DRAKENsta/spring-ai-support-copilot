package dev.ledgerly.copilot.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.ledgerly.copilot.support.TestJwtConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class SupportCopilotIT extends AbstractCopilotIT {

    @Autowired
    ObjectMapper mapper;

    @Test
    void rejectsMissingCredentials() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> response = rest.postForEntity("/api/v1/qa",
                new HttpEntity<>("{\"question\":\"hello\"}", headers), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void unauthenticatedDocumentListIsUnauthorized() {
        ResponseEntity<String> response = rest.getForEntity("/api/v1/documents", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void agentCannotIngestDocuments() {
        HttpHeaders headers = agentLedgerly();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<String> response = rest.postForEntity("/api/v1/documents",
                new HttpEntity<>(uploadBody("agent-blocked.md", "Agents cannot upload."), headers), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void tokenWithoutTenantIsForbidden() {
        HttpHeaders headers = bearer(TestJwtConfig.tokenWithoutTenant("no-tenant", "agent"));
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> response = rest.postForEntity("/api/v1/qa",
                new HttpEntity<>("{\"question\":\"hello\",\"product\":\"billing\"}", headers),
                String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void ingestAskTriageAndCache() throws Exception {
        HttpHeaders admin = adminLedgerly();
        String markdown = """
                # Refunds
                The first-subscription refund window is 14 days.
                Duplicate charges must be reported within 60 days.
                """;
        HttpHeaders uploadHeaders = adminLedgerly();
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<String> accepted = rest.postForEntity("/api/v1/documents",
                new HttpEntity<>(uploadBody("refunds-and-credits.md", markdown), uploadHeaders), String.class);
        assertThat(accepted.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        JsonNode ingest = mapper.readTree(accepted.getBody());
        String jobId = ingest.path("jobId").asText();

        await().atMost(Duration.ofSeconds(40)).untilAsserted(() -> {
            ResponseEntity<String> job = rest.exchange("/api/v1/ingestion-jobs/" + jobId,
                    HttpMethod.GET, new HttpEntity<>(admin), String.class);
            assertThat(job.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(mapper.readTree(job.getBody()).path("status").asText()).isEqualTo("COMPLETED");
        });

        HttpHeaders jsonHeaders = agentLedgerly();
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

        ResponseEntity<String> me = rest.exchange("/api/v1/me", HttpMethod.GET,
                new HttpEntity<>(agentLedgerly()), String.class);
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode meBody = mapper.readTree(me.getBody());
        assertThat(meBody.path("tenantId").asText()).isEqualTo("ledgerly");
        assertThat(meBody.path("roles").toString()).contains("AGENT");
    }

    @Test
    void crossTenantDocumentAccessIsIsolated() throws Exception {
        String ledgerlyDoc = ingestAndWait(adminLedgerly(), "ledgerly-only.md",
                "Ledgerly confidential dunning policy starts on day 10.");
        String acmeDoc = ingestAndWait(adminAcme(), "acme-only.md",
                "Acme refund window is 3 days and must never leak to Ledgerly.");

        ResponseEntity<String> stolen = rest.exchange("/api/v1/documents/" + ledgerlyDoc, HttpMethod.GET,
                new HttpEntity<>(adminAcme()), String.class);
        assertThat(stolen.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(stolen.getBody()).contains("Document not found");

        ResponseEntity<String> acmeList = rest.exchange("/api/v1/documents", HttpMethod.GET,
                new HttpEntity<>(adminAcme()), String.class);
        assertThat(acmeList.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(acmeList.getBody()).contains(acmeDoc);
        assertThat(acmeList.getBody()).doesNotContain(ledgerlyDoc);

        HttpHeaders acmeAgent = agentAcme();
        acmeAgent.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> qa = rest.postForEntity("/api/v1/qa",
                new HttpEntity<>("{\"question\":\"When does dunning start?\",\"product\":\"billing\"}", acmeAgent),
                String.class);
        assertThat(qa.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode qaBody = mapper.readTree(qa.getBody());
        assertThat(qaBody.path("answer").asText()).doesNotContain("day 10");
        if (qaBody.path("citations").isArray()) {
            qaBody.path("citations").forEach(citation ->
                    assertThat(citation.path("title").asText()).doesNotContain("ledgerly-only"));
        }
    }

    @Test
    void serviceApiKeyStillWorksAndBearerWinsWhenBothAreSent() {
        ResponseEntity<String> keyOnly = rest.exchange("/api/v1/documents", HttpMethod.GET,
                new HttpEntity<>(apiKey("demo-key-ledgerly")), String.class);
        assertThat(keyOnly.getStatusCode()).isEqualTo(HttpStatus.OK);

        HttpHeaders mixed = agentLedgerly();
        mixed.add("X-API-Key", "demo-key-ledgerly");
        ResponseEntity<String> mixedList = rest.exchange("/api/v1/documents", HttpMethod.GET,
                new HttpEntity<>(mixed), String.class);
        assertThat(mixedList.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void healthIsPublic() {
        ResponseEntity<String> health = rest.getForEntity("/actuator/health", String.class);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void prometheusIsPublic() {
        ResponseEntity<String> metrics = rest.getForEntity("/actuator/prometheus", String.class);
        assertThat(metrics.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(metrics.getBody()).contains("jvm_");
    }

    private String ingestAndWait(HttpHeaders admin, String filename, String markdown) throws Exception {
        HttpHeaders uploadHeaders = new HttpHeaders();
        uploadHeaders.putAll(admin);
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<String> accepted = rest.postForEntity("/api/v1/documents",
                new HttpEntity<>(uploadBody(filename, markdown), uploadHeaders), String.class);
        assertThat(accepted.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        JsonNode ingest = mapper.readTree(accepted.getBody());
        String jobId = ingest.path("jobId").asText();
        String documentId = ingest.path("documentId").asText();
        await().atMost(Duration.ofSeconds(40)).untilAsserted(() -> {
            ResponseEntity<String> job = rest.exchange("/api/v1/ingestion-jobs/" + jobId,
                    HttpMethod.GET, new HttpEntity<>(admin), String.class);
            assertThat(job.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(mapper.readTree(job.getBody()).path("status").asText()).isEqualTo("COMPLETED");
        });
        UUID.fromString(documentId);
        return documentId;
    }

    private MultiValueMap<String, Object> uploadBody(String filename, String markdown) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(markdown.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return filename;
            }
        });
        body.add("title", filename);
        body.add("product", "billing");
        return body;
    }
}
