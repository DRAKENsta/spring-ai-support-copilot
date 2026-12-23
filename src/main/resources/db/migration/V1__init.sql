CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE api_keys (
    id              UUID PRIMARY KEY,
    name            VARCHAR(120) NOT NULL,
    key_hash        VARCHAR(64) NOT NULL UNIQUE,
    tenant_id       VARCHAR(80) NOT NULL,
    rate_capacity   INTEGER,
    enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE documents (
    id              UUID PRIMARY KEY,
    tenant_id       VARCHAR(80) NOT NULL,
    product         VARCHAR(80) NOT NULL,
    title           VARCHAR(300) NOT NULL,
    source_filename VARCHAR(300) NOT NULL,
    content_type    VARCHAR(120) NOT NULL,
    status          VARCHAR(32) NOT NULL,
    current_version INTEGER NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ
);

CREATE INDEX idx_documents_tenant_product ON documents (tenant_id, product) WHERE deleted_at IS NULL;

CREATE TABLE document_versions (
    id              UUID PRIMARY KEY,
    document_id     UUID NOT NULL REFERENCES documents(id),
    version         INTEGER NOT NULL,
    content_sha256  VARCHAR(64) NOT NULL,
    raw_bytes       BYTEA NOT NULL,
    extracted_text  TEXT,
    chunk_count     INTEGER NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (document_id, version)
);

CREATE TABLE document_chunks (
    id              UUID PRIMARY KEY,
    document_id     UUID NOT NULL REFERENCES documents(id),
    version_id      UUID NOT NULL REFERENCES document_versions(id),
    chunk_index     INTEGER NOT NULL,
    content         TEXT NOT NULL,
    token_estimate  INTEGER NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_chunks_document ON document_chunks (document_id);

CREATE TABLE ingestion_jobs (
    id              UUID PRIMARY KEY,
    document_id     UUID NOT NULL REFERENCES documents(id),
    version_id      UUID NOT NULL REFERENCES document_versions(id),
    tenant_id       VARCHAR(80) NOT NULL,
    status          VARCHAR(32) NOT NULL,
    attempt_count   INTEGER NOT NULL DEFAULT 0,
    error_message   TEXT,
    idempotency_key VARCHAR(120) NOT NULL UNIQUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at    TIMESTAMPTZ
);

CREATE INDEX idx_jobs_status ON ingestion_jobs (status);

CREATE TABLE vector_store (
    id          UUID DEFAULT uuid_generate_v4() PRIMARY KEY,
    content     TEXT,
    metadata    JSON,
    embedding   vector(${embeddingDimensions})
);

CREATE INDEX vector_store_embedding_hnsw
    ON vector_store USING HNSW (embedding vector_cosine_ops);

-- Demo keys. SHA-256 hex of the raw key. Raw keys are documented in the README.
-- demo-key-ledgerly
INSERT INTO api_keys (id, name, key_hash, tenant_id, rate_capacity, enabled)
VALUES (
    '11111111-1111-1111-1111-111111111111',
    'demo',
    '96cfc085c2f8d73e2776aac06563d00b7f9e132d0684607d1d12e14f1fb42820',
    'ledgerly',
    60,
    TRUE
);

-- loadtest-key-ledgerly (higher burst for k6)
INSERT INTO api_keys (id, name, key_hash, tenant_id, rate_capacity, enabled)
VALUES (
    '22222222-2222-2222-2222-222222222222',
    'loadtest',
    '3774b5fc5c8ed775fb7a9ab4b326386970f424f933610fcbcd11d68f73b807dc',
    'ledgerly',
    10000,
    TRUE
);

-- ratelimit-key-ledgerly (tight bucket so k6 can observe 429s)
INSERT INTO api_keys (id, name, key_hash, tenant_id, rate_capacity, enabled)
VALUES (
    '33333333-3333-3333-3333-333333333333',
    'ratelimit-demo',
    '793f10f73831bdc570cb430b9493db23159cd356b51990d6bd18375f1c718eda',
    'ledgerly',
    5,
    TRUE
);
