CREATE TABLE refresh_tokens (
  token_hash VARCHAR(64) PRIMARY KEY,
  family_id UUID NOT NULL,
  user_run VARCHAR(12) NOT NULL REFERENCES users(run) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL,
  expires_at TIMESTAMPTZ NOT NULL,
  revoked_at TIMESTAMPTZ
);

CREATE INDEX refresh_tokens_family_idx ON refresh_tokens(family_id);
