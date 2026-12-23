-- Alaap V2: Supporting tables for E2EE Public Keys and FCM Push Tokens

-- Public identity keys for End-to-End Encryption (private keys NEVER leave the client device)
CREATE TABLE user_device_keys (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    key_id         VARCHAR(100) NOT NULL,
    device_name    VARCHAR(120),
    algorithm      VARCHAR(40) NOT NULL DEFAULT 'X25519',
    public_key     TEXT NOT NULL,
    signed_prekey  TEXT,
    active         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_user_device_key UNIQUE (user_id, key_id)
);
CREATE INDEX idx_device_keys_user_active ON user_device_keys (user_id, active);

-- Firebase Cloud Messaging registration tokens for background push notifications
CREATE TABLE user_fcm_tokens (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token       VARCHAR(512) NOT NULL UNIQUE,
    platform    VARCHAR(20) NOT NULL CHECK (platform IN ('ANDROID', 'IOS', 'WEB')),
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_fcm_tokens_user_active ON user_fcm_tokens (user_id, active);
