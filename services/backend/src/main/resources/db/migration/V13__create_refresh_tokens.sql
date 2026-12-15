CREATE SCHEMA IF NOT EXISTS auth;

CREATE TABLE auth.refresh_tokens (
                                     id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                     user_id     UUID        NOT NULL,
                                     family_id   UUID        NOT NULL,
                                     token_hash  VARCHAR(64) NOT NULL,
                                     client_type VARCHAR(10),
                                     expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
                                     revoked_at  TIMESTAMP WITH TIME ZONE,
                                     created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                     updated_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                     CONSTRAINT uq_refresh_tokens_hash  UNIQUE (token_hash),
                                     CONSTRAINT chk_refresh_client_type CHECK (client_type IN ('WEB', 'MOBILE'))
);

CREATE INDEX idx_refresh_tokens_user    ON auth.refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family  ON auth.refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_expires ON auth.refresh_tokens (expires_at);