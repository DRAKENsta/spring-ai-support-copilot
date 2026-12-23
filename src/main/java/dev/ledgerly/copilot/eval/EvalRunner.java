package dev.ledgerly.copilot.eval;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.ledgerly.copilot.api.dto.QaRequest;
import dev.ledgerly.copilot.api.dto.QaResponse;
import dev.ledgerly.copilot.api.dto.TriageRequest;
import dev.ledgerly.copilot.api.dto.TriageResponse;
import dev.ledgerly.copilot.document.DocumentService;
import dev.ledgerly.copilot.persistence.IngestionJobRepository;
import dev.ledgerly.copilot.rag.QaService;
import dev.ledgerly.copilot.rag.RetrievalService;
import dev.ledgerly.copilot.triage.TriageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Component
@Profile("eval")
public class EvalRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EvalRunner.class);

    private final DocumentService documentService;
    private final IngestionJobRepository jobs;
    private final RetrievalService retrievalService;
    private final QaService qaService;
    private final TriageService triageService;
    private final ChatModel chatModel;
    private final ObjectMapper objectMapper;
    private final ApplicationContext context;

    @Value("classpath:eval/golden-qa.json")
    private Resource dataset;

    @Value("${copilot.eval.output:eval/results/latest.json}")
    private String outputPath;

    public EvalRunner(DocumentService documentService,
                      IngestionJobRepository jobs,
                      RetrievalService retrievalService,
                      QaService qaService,
                      TriageService triageService,
                      ChatModel chatModel,
                      ObjectMapper objectMapper,
                      ApplicationContext context) {
        this.documentService = documentService;
        this.jobs = jobs;
        this.retrievalService = retrievalService;
        this.qaService = qaService;
        this.triageService = triageService;
        this.chatModel = chatModel;
        this.objectMapper = objectMapper;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        log.info("Starting evaluation harness");
        ingestSampleDocs();
        // Give the broker a moment after the last job is marked complete.
        Thread.sleep(1000);
        JsonNode root = objectMapper.readTree(dataset.getInputStream());
        String tenantId = root.path("tenantId").asText("ledgerly");
        String product = root.path("product").asText("billing");

        YesNoJudge judge = new YesNoJudge(chatModel);

        int retrievalHits = 0;
        int retrievalTotal = 0;
        int relevancyPass = 0;
        int faithfulnessPass = 0;
        int lexicalHits = 0;
        int answerTotal = 0;
        int refusalCorrect = 0;
        ArrayNode questionResults = objectMapper.createArrayNode();

        for (JsonNode q : root.path("questions")) {
            String question = q.path("question").asText();
            String expectedDoc = q.path("expectedDoc").isNull() ? null : q.path("expectedDoc").asText(null);
            boolean expectRefusal = q.path("expectRefusal").asBoolean(false);
            RetrievalService.RetrievalResult retrieval = retrievalService.retrieve(question, tenantId, product, 5, null);
            boolean hit = expectedDoc == null
                    ? retrieval.isEmpty()
                    : retrieval.chunks().stream().anyMatch(c -> expectedDoc.equalsIgnoreCase(filenameOf(c.title(), c.documentId())));
            if (expectedDoc != null) {
                retrievalTotal++;
                if (retrieval.chunks().stream().anyMatch(c -> titleMatches(c.title(), expectedDoc))) {
                    retrievalHits++;
                    hit = true;
                } else {
                    hit = false;
                }
            }

            QaResponse answer = qaService.answer(tenantId, new QaRequest(question, product, 5, null));
            ObjectNode row = objectMapper.createObjectNode();
            row.put("id", q.path("id").asText());
            row.put("question", question);
            row.put("retrievalHit", hit);
            row.put("refused", answer.refused());
            row.put("answer", answer.answer());
            if (!retrieval.chunks().isEmpty()) {
                row.put("topScore", retrieval.chunks().get(0).score());
            }
            log.info("Evaluated {} retrievalHit={} refused={}", q.path("id").asText(), hit, answer.refused());

            if (expectRefusal) {
                if (answer.refused()) {
                    refusalCorrect++;
                }
            } else {
                answerTotal++;
                boolean lexical = lexicalMatch(answer.answer(), q.path("mustContain"));
                if (lexical) {
                    lexicalHits++;
                }
                row.put("lexicalMatch", lexical);
                String ctx = retrieval.chunks().stream()
                        .map(c -> c.title() + " chunk " + c.chunkIndex() + ":\n" + c.content())
                        .reduce((a, b) -> a + "\n\n" + b)
                        .orElse("");
                try {
                    YesNoJudge.Verdict rel = judge.relevant(question, ctx, answer.answer());
                    row.put("relevant", rel.pass());
                    row.put("relevancyJudge", rel.raw());
                    if (rel.pass()) {
                        relevancyPass++;
                    }
                } catch (Exception e) {
                    row.put("relevant", false);
                    row.put("relevancyError", e.getMessage());
                }
                try {
                    YesNoJudge.Verdict faith = judge.faithful(ctx, answer.answer());
                    row.put("faithful", faith.pass());
                    row.put("faithfulnessJudge", faith.raw());
                    if (faith.pass()) {
                        faithfulnessPass++;
                    }
                } catch (Exception e) {
                    row.put("faithful", false);
                    row.put("faithfulnessError", e.getMessage());
                }
            }
            questionResults.add(row);
        }

        int triageCorrect = 0;
        int triageTotal = 0;
        ArrayNode ticketResults = objectMapper.createArrayNode();
        for (JsonNode t : root.path("tickets")) {
            triageTotal++;
            TriageResponse triage = triageService.triage(tenantId,
                    new TriageRequest(t.path("subject").asText(), t.path("body").asText(), product));
            boolean categoryOk = t.path("expectedCategory").asText().equalsIgnoreCase(triage.category());
            boolean teamOk = t.path("expectedTeam").asText().equalsIgnoreCase(triage.suggestedTeam());
            boolean ok = categoryOk && teamOk;
            if (ok) {
                triageCorrect++;
            }
            ObjectNode row = objectMapper.createObjectNode();
            row.put("id", t.path("id").asText());
            row.put("category", triage.category());
            row.put("team", triage.suggestedTeam());
            row.put("priority", triage.priority());
            row.put("fallbackUsed", triage.fallbackUsed());
            row.put("correct", ok);
            ticketResults.add(row);
            log.info("Triaged {} category={} team={} correct={}", t.path("id").asText(),
                    triage.category(), triage.suggestedTeam(), ok);
        }

        ObjectNode report = objectMapper.createObjectNode();
        report.put("generatedAt", Instant.now().toString());
        report.put("retrievalHitRateAt5", retrievalTotal == 0 ? 0 : (double) retrievalHits / retrievalTotal);
        report.put("retrievalHits", retrievalHits);
        report.put("retrievalTotal", retrievalTotal);
        report.put("answerRelevancePassRate", answerTotal == 0 ? 0 : (double) relevancyPass / answerTotal);
        report.put("answerFaithfulnessPassRate", answerTotal == 0 ? 0 : (double) faithfulnessPass / answerTotal);
        report.put("lexicalMatchRate", answerTotal == 0 ? 0 : (double) lexicalHits / answerTotal);
        report.put("refusalCorrect", refusalCorrect);
        report.put("triageAccuracy", triageTotal == 0 ? 0 : (double) triageCorrect / triageTotal);
        report.put("triageCorrect", triageCorrect);
        report.put("triageTotal", triageTotal);
        report.set("questions", questionResults);
        report.set("tickets", ticketResults);

        Path out = Path.of(outputPath);
        Files.createDirectories(out.getParent());
        Files.writeString(out, objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        log.info("Wrote evaluation report to {}", out.toAbsolutePath());
        System.out.println(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        SpringApplication.exit(context, () -> 0);
    }

    private void ingestSampleDocs() throws Exception {
        boolean alreadyIndexed = documentService.list("ledgerly").stream()
                .anyMatch(doc -> "INDEXED".equals(doc.status()));
        if (alreadyIndexed) {
            log.info("Sample documents already indexed; skipping ingest");
            return;
        }
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:kb/*.md");
        List<UUID> jobIds = new ArrayList<>();
        for (Resource resource : resources) {
            String filename = resource.getFilename();
            byte[] bytes = resource.getInputStream().readAllBytes();
            var accepted = documentService.ingestBytes("ledgerly", "billing", filename, filename, "text/markdown", bytes);
            jobIds.add(accepted.jobId());
        }
        long deadline = System.currentTimeMillis() + 180_000;
        for (UUID jobId : jobIds) {
            while (System.currentTimeMillis() < deadline) {
                var job = jobs.findById(jobId).orElseThrow();
                if ("COMPLETED".equals(job.getStatus()) || "FAILED".equals(job.getStatus())) {
                    if ("FAILED".equals(job.getStatus())) {
                        throw new IllegalStateException("Ingestion failed for " + jobId + ": " + job.getErrorMessage());
                    }
                    break;
                }
                Thread.sleep(500);
            }
        }
    }

    private boolean titleMatches(String title, String expectedDoc) {
        if (title == null) {
            return false;
        }
        return title.equalsIgnoreCase(expectedDoc) || title.toLowerCase(Locale.ROOT).contains(expectedDoc.replace(".md", ""));
    }

    private String filenameOf(String title, String documentId) {
        return title;
    }

    private boolean lexicalMatch(String answer, JsonNode mustContain) {
        if (answer == null) {
            return false;
        }
        String lower = answer.toLowerCase(Locale.ROOT);
        for (JsonNode token : mustContain) {
            if (!lower.contains(token.asText().toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        return mustContain.size() > 0;
    }
}
