# Ledgerly Support Copilot

Production-style Spring AI backend for support-ticket triage and knowledge-base Q&A. Built as a portfolio project for senior Java/Spring interviews: RAG on PostgreSQL + pgvector, async ingestion on Kafka, Redis caching and rate limits, and a local-first model path through Ollama.

The fictional product is **Ledgerly**, a SaaS billing platform. The bundled help-center articles cover plans, invoices, refunds, payments, tax, dunning, webhooks, and account access.

## Architecture

```mermaid
flowchart LR
  Client[Client / UI] -->|X-API-Key| API[Spring Boot API]
  API --> Auth[API key auth]
  API --> RL[Bucket4j Redis rate limit]
  API --> Docs[Document service]
  Docs -->|job after commit| Kafka[(Kafka KRaft)]
  Kafka --> Worker[Ingestion consumer]
  Worker --> Parse[Parse + chunk]
  Parse --> Embed[Embedding model]
  Embed --> PG[(PostgreSQL + pgvector)]
  API --> RAG[Retrieval + QA / triage]
  RAG --> PG
  RAG --> Cache[(Redis response cache)]
  RAG --> Chat[Chat model]
  Chat --> Ollama[Ollama]
  Chat --> OpenAI[OpenAI-compatible / xAI]
  API --> Prom[Prometheus]
  Prom --> Graf[Grafana]
  API --> OTEL[OpenTelemetry / Jaeger]
```

## Ingestion sequence

```mermaid
sequenceDiagram
  participant C as Client
  participant A as API
  participant K as Kafka
  participant W as Ingestion worker
  participant V as pgvector
  C->>A: POST /api/v1/documents
  A->>A: Persist document + version + job
  A-->>C: 202 jobId
  A->>K: ingestion job after transaction commit
  K->>W: consume job
  W->>W: parse, chunk, embed
  W->>V: upsert chunks with tenant/product metadata
  W->>W: mark job COMPLETED
  Note over W,K: Failures retry, then land on kb.ingestion.jobs.DLT
```

## Query sequence

```mermaid
sequenceDiagram
  participant C as Client
  participant A as API
  participant R as Redis
  participant V as pgvector
  participant M as Chat model
  C->>A: POST /api/v1/qa
  A->>V: top-k search with tenant/product filter
  A->>R: lookup hash(normalized question + retrieval context)
  alt cache hit
    R-->>A: cached answer
  else miss
    A->>M: grounded prompt with untrusted context markers
    M-->>A: answer or INSUFFICIENT_CONTEXT
    A->>R: store with TTL
  end
  A-->>C: answer + citations
```

## Design decisions

**Chunking.** Recursive character splitting at 900 characters with 150 characters of overlap. Paragraph and sentence boundaries are preferred so citations stay readable. Overlap reduces the chance that a policy sentence is split across two chunks and missed.

**Why pgvector.** Document metadata already lives in PostgreSQL. Keeping embeddings next to versions, jobs, and API keys avoids a second datastore and lets metadata filters (`tenantId`, `product`) run in the same query as ANN search. HNSW + cosine distance is the default.

**Similarity threshold.** Default cosine threshold is **0.45** for `nomic-embed-text`. On this corpus, in-domain questions scored 0.51–0.79 at top-1, while off-topic questions such as "What is the capital of France?" peaked near 0.42. A 0.35 cutoff let those off-topic questions through to the chat model. The threshold is embedding-model specific and should be remeasured if the embedding model changes.

**Cache design.** The cache key is `SHA-256(tenant | product | normalized question | retrieval context hash)`. Retrieval still runs on every request so a re-index invalidates answers automatically. The expensive part, the chat completion, is what gets cached. TTL defaults to 10 minutes. Because retrieval still runs, a cache hit is tens to hundreds of milliseconds, not a pure Redis round trip.

**Semantic cache.** Disabled by default. A semantic cache can raise hit rate for paraphrases, but it also risks serving a nearby answer to a question whose policy details differ ("14-day refund" vs "60-day duplicate charge"). Exact-key caching is the safer default for support content.

**Provider abstraction.** Spring AI `ChatModel` and `EmbeddingModel` sit behind `ModelGateway`. Compose defaults to Ollama (`llama3.2:3b` + `nomic-embed-text`, 768 dimensions). Set `COPILOT_CHAT_PROVIDER=openai` and `OPENAI_BASE_URL` / `OPENAI_API_KEY` for OpenAI or xAI/Grok. Changing the embedding model requires matching `COPILOT_EMBEDDING_DIMENSIONS` and a fresh vector table.

**Structured triage.** `BeanOutputConverter` asks for JSON. The service validates enums, extracts JSON from messy model text, and falls back to a deterministic keyword classifier if the model output is unusable.

**Kafka publish timing.** Ingestion jobs are published in `afterCommit` so a consumer cannot observe a job id before the database transaction is visible.

## Run locally

Requirements: Docker and Docker Compose. No API key is required.

```bash
docker compose up --build
```

That starts the app, Postgres + pgvector, Redis, Kafka, Ollama (pulls `nomic-embed-text` and `llama3.2:3b`), Prometheus, Grafana, and Jaeger.

The Ollama init container uses `ollama pull --insecure`. Some restricted DNS environments resolve the model CDN into a non-public range, and Ollama otherwise rejects the redirect. On a normal network the flag is unnecessary and can be removed.

Then seed the help center and fire demo queries:

```bash
./scripts/seed.sh
```

Useful URLs:

| Surface | URL |
| --- | --- |
| UI | http://localhost:8080 |
| Swagger | http://localhost:8080/swagger-ui.html |
| Health | http://localhost:8080/actuator/health |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 (admin/admin) |
| Jaeger | http://localhost:16686 |

Demo API keys (send as `X-API-Key`):

| Key | Purpose |
| --- | --- |
| `demo-key-ledgerly` | Interactive use, 60 req/min |
| `loadtest-key-ledgerly` | k6, high limit |
| `ratelimit-key-ledgerly` | Tight 5-token bucket |

### OpenAI-compatible providers

```bash
export COPILOT_CHAT_PROVIDER=openai
export COPILOT_EMBEDDING_PROVIDER=openai
export OPENAI_API_KEY=...
export OPENAI_BASE_URL=https://api.openai.com   # or https://api.x.ai
export COPILOT_EMBEDDING_DIMENSIONS=1536
```

Re-create the Postgres volume after changing embedding dimensions.

## API

- `POST /api/v1/documents` — multipart upload, returns 202
- `GET /api/v1/documents` / `GET /api/v1/documents/{id}`
- `POST /api/v1/documents/{id}/reindex`
- `DELETE /api/v1/documents/{id}`
- `GET /api/v1/ingestion-jobs/{id}`
- `POST /api/v1/qa` — JSON answer with citations
- `POST /api/v1/qa/stream` — SSE (`citations`, `token`, `done`)
- `POST /api/v1/triage` — category, priority, sentiment, team, drafted reply

Errors use RFC 7807 `application/problem+json`.

## Screenshots

Captured from the compose stack with Ollama after the sample docs were indexed.

![Ask the knowledge base](docs/screenshots/ui-after-ask.png)

![Triage a duplicate-charge ticket](docs/screenshots/ui-after-triage.png)

![OpenAPI UI](docs/screenshots/swagger.png)

![Grafana dashboard after the load test](docs/screenshots/grafana-dashboard.png)

## Evaluation

```bash
./scripts/eval.sh
```

The harness uses the already-indexed sample docs when they are present, measures retrieval hit-rate@5, scores lexical match against required phrases, and runs an LLM-as-judge for relevance and faithfulness. Spring AI's `RelevancyEvaluator` and `FactCheckingEvaluator` require the judge to reply with exactly `yes` or `no`. `llama3.2:3b` often adds punctuation, so the harness uses the same yes/no questions and accepts a leading yes/no token. Raw judge replies are stored in `eval/results/latest.json`.

Measured on 2026-12-23 against the compose stack with Ollama `llama3.2:3b` + `nomic-embed-text`, similarity threshold 0.45:

| Metric | Result |
| --- | --- |
| Retrieval hit-rate@5 | 11/11 = 1.00 |
| Lexical match | 11/11 = 1.00 |
| Refusal on out-of-domain question | 1/1 |
| Answer faithfulness (LLM judge) | 8/11 = 0.727 |
| Answer relevance (LLM judge) | 2/11 = 0.182 |
| Triage category + team | 4/6 = 0.667 |

The answers themselves were usable: every in-domain golden question contained the required policy phrase, including `$149`, `next billing cycle`, `14`, `60`, `day 1/3/7`, `day 10`, `INV-`, `VAT`, `Ledgerly-Signature`, `Owner`, and `cannot`. The 3B judge was harsh and inconsistent. It marked several of those correct answers as not relevant, including the duplicate-charge and invoice-number answers. Treat the judge scores as a measurement of this local model, not as a substitute for the lexical and retrieval checks.

Triage misses on this run: the VAT ticket was labeled `BILLING` / `BILLING_OPS`, and the webhook-signature ticket was labeled `BILLING` / `BILLING_OPS`. Duplicate-charge, declined-card, downgrade, and chargeback tickets matched the expected category and team. The chargeback ticket used the keyword fallback.

## Load test

```bash
k6 run loadtest/qa-cached-vs-uncached.js
k6 run loadtest/rate-limit.js
```

Measured on the same machine that ran the compose stack:

| Item | Value |
| --- | --- |
| CPU | 4 vCPU, Intel Xeon Processor, x86_64 |
| Memory | 15 GiB |
| OS | Ubuntu 24.04.5 LTS |
| Docker | 29.1.3 |
| k6 | v0.57.0 |
| Models | Ollama `llama3.2:3b` + `nomic-embed-text` |

| Scenario | Requests | Throughput | Latency |
| --- | --- | --- | --- |
| Uncached QA, 1 VU, 90s, unique questions | 17 | 0.19 req/s | avg 5446 ms, median 4964 ms, p95 8355 ms, max 8616 ms |
| Cached QA, 4 VUs, 40s, warmed key | 678 | 17.0 req/s | avg 136 ms, median 100 ms, p95 289 ms, max 1358 ms |
| Rate limit, 4 VUs, 20s, key capacity 5 / 60s | 85,381 | 4,269 req/s | 6 HTTP 200, 85,375 HTTP 429 |

All 695 cached/uncached checks returned HTTP 200. Cached QA still embeds the question and searches pgvector, which is why hit latency is about 100 ms rather than a few milliseconds. The rate-limit key allows 5 tokens per 60 seconds; 6 successes in 20 seconds is consistent with greedy refill during the test. Raw k6 summaries are in `loadtest/results/`.

These numbers are from one CPU-only laptop-class VM. They are not a production capacity claim.

## Security notes

- API keys are stored as SHA-256 hashes. Demo keys are for local compose only.
- Uploads are limited to 5 MB and to PDF / Markdown / HTML / TXT.
- Questions and tickets have length limits.
- Retrieved documents are wrapped as untrusted context. The system prompt tells the model to ignore instructions inside that context.
- Heuristic jailbreak detection is logged and metered. It is **not** a complete prompt-injection defense. A determined attacker can still try to override instructions; the grounded-answer and refusal path reduce, but do not eliminate, that risk.
- Model calls are wrapped in Resilience4j retry, timeout, and circuit breaker.
- Per-key rate limits use a Redis token bucket (Bucket4j).

## Tests

```bash
mvn verify
```

23 tests, 0 failures: 20 unit tests and 3 Testcontainers integration tests. Unit tests cover chunking, cache keys, prompt-guard heuristics, parsing, triage validation/fallback, and yes/no judge parsing. The integration test starts pgvector, Redis, and Kafka with Testcontainers and stubs the chat and embedding models.

## AWS

`terraform/` describes ECS Fargate, RDS PostgreSQL, ElastiCache Redis, optional MSK, and optional Bedrock IAM. Kafka is off by default in cloud: a Postgres outbox is enough until ingestion volume needs a broker. `terraform validate` is the intended check; do not apply unless you want billable resources. The task definition still expects an OpenAI-compatible endpoint; Bedrock IAM is prepared, and a Bedrock Spring AI starter is left as follow-up work.

## What I would do next

- Hybrid search (BM25 + vector) for invoice numbers and SKU-like tokens
- Citation verification that every cited chunk was actually retrieved
- A stronger local judge, or a hosted judge, because `llama3.2:3b` is a weak evaluator
- Few-shot triage examples for tax and webhook tickets
- Outbox table as a second line of defense behind after-commit Kafka publish
- Per-tenant embedding collections and dimension migration tooling
- Human feedback loop on triage drafts
