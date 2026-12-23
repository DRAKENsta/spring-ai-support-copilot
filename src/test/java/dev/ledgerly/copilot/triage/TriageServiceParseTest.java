package dev.ledgerly.copilot.triage;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.ledgerly.copilot.metrics.CopilotMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class TriageServiceParseTest {

    @Test
    void extractsJsonEmbeddedInProse() {
        TriageService service = new TriageService(
                mock(dev.ledgerly.copilot.rag.RetrievalService.class),
                mock(dev.ledgerly.copilot.model.ModelGateway.class),
                new TriageValidator(),
                new dev.ledgerly.copilot.security.PromptGuard(),
                new CopilotMetrics(new SimpleMeterRegistry(), new dev.ledgerly.copilot.config.CopilotProperties()),
                new ObjectMapper()
        );
        String raw = """
                Sure, here is the result:
                {"category":"BILLING","priority":"HIGH","sentiment":"NEGATIVE","suggestedTeam":"BILLING_OPS","draftedReply":"We will review the duplicate charge."}
                """;
        TriageModelOutput output = service.parse(raw);
        assertThat(output).isNotNull();
        assertThat(output.category()).isEqualTo("BILLING");
    }

    @Test
    void returnsNullForInvalidJson() {
        TriageService service = new TriageService(
                mock(dev.ledgerly.copilot.rag.RetrievalService.class),
                mock(dev.ledgerly.copilot.model.ModelGateway.class),
                new TriageValidator(),
                new dev.ledgerly.copilot.security.PromptGuard(),
                new CopilotMetrics(new SimpleMeterRegistry(), new dev.ledgerly.copilot.config.CopilotProperties()),
                new ObjectMapper()
        );
        assertThat(service.parse("not json at all")).isNull();
    }
}
