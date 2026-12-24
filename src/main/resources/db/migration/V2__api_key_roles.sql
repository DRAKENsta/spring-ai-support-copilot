ALTER TABLE api_keys ADD COLUMN roles VARCHAR(120) NOT NULL DEFAULT 'ADMIN';

UPDATE api_keys SET roles = 'ADMIN';

-- Service-to-service key for a second tenant. Raw key: demo-key-acme
INSERT INTO api_keys (id, name, key_hash, tenant_id, rate_capacity, enabled, roles)
VALUES (
    '44444444-4444-4444-4444-444444444444',
    'acme-service',
    '8649cdebee753898fd50e01408a9e438aa5090249bc3e51b65f33dce973b0873',
    'acme',
    60,
    TRUE,
    'ADMIN'
);
