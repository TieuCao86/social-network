CREATE TABLE auth.password_reset_otps (
                                          id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                          user_id     UUID        NOT NULL,
                                          otp_hash    VARCHAR(64) NOT NULL,
                                          attempts    INT         NOT NULL DEFAULT 0,
                                          expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
                                          consumed_at TIMESTAMP WITH TIME ZONE,
                                          created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                          updated_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_pwd_reset_user_created ON auth.password_reset_otps (user_id, created_at DESC);
CREATE INDEX idx_pwd_reset_expires      ON auth.password_reset_otps (expires_at);