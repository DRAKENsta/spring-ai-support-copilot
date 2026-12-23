# AWS notes (do not apply from this repo's CI)

This stack is a reference layout for ECS Fargate, RDS PostgreSQL (pgvector must be enabled with `CREATE EXTENSION vector` after provision), ElastiCache Redis, and optional MSK.

Kafka is optional in cloud (`enable_msk`, default `false`). For a first production cut, ingestion can run on the API instances with a transactional outbox in Postgres. That removes a broker from the critical path while the document volume is modest. Turn MSK on when ingestion throughput or replay requirements justify it.

Bedrock is optional (`enable_bedrock`), which grants the task role permission to invoke models. The application in this repo talks to Ollama or an OpenAI-compatible endpoint; wiring a Bedrock starter is left as a follow-up. Set `OPENAI_API_KEY` and `OPENAI_BASE_URL` through Secrets Manager in a real deployment. The task definition here is intentionally incomplete on secrets wiring so `terraform validate` can run without live credentials.

RDS engine 16 supports the pgvector extension on current AWS regions; confirm the extension is available in the target region before apply.

Do not run `terraform apply` unless you intend to create billable resources.
