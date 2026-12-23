-- Alaap V1: Core Identity, Connections, Messaging, Calling, Notifications, Admin & Audit Schema
-- All internal identifiers use UUID. Zero email/phone fields required.

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. users
CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username        VARCHAR(40) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                    CHECK (status IN ('ACTIVE', 'SUSPENDED', 'DELETED')),
    last_active_at  TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ
);
CREATE UNIQUE INDEX ux_users_username_lower ON users (LOWER(username));
CREATE INDEX idx_users_status_created ON users (status, created_at DESC);
CREATE INDEX idx_users_last_active ON users (last_active_at DESC);

-- 2. user_credentials (passwords & recovery codes stored exclusively as hashes)
CREATE TABLE user_credentials (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id               UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    password_hash         VARCHAR(255) NOT NULL,
    recovery_code_hashes  JSONB NOT NULL DEFAULT '[]'::jsonb,
    failed_login_attempts INT NOT NULL DEFAULT 0,
    locked_until          TIMESTAMPTZ,
    password_changed_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. user_profiles (age & gender stored privately; visibility governed by user_privacy_settings)
CREATE TABLE user_profiles (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    full_name          VARCHAR(100) NOT NULL,
    age                INT NOT NULL CHECK (age >= 13 AND age <= 120),
    gender             VARCHAR(30) NOT NULL,
    bio                VARCHAR(500),
    country            VARCHAR(80),
    preferred_language VARCHAR(20) DEFAULT 'en',
    avatar_object_key  VARCHAR(255),
    avatar_url         VARCHAR(512),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4. user_privacy_settings
CREATE TABLE user_privacy_settings (
    id                         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                    UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    profile_visibility         VARCHAR(20) NOT NULL DEFAULT 'EVERYONE'
                               CHECK (profile_visibility IN ('EVERYONE', 'CONNECTIONS', 'NOBODY')),
    age_visibility             VARCHAR(20) NOT NULL DEFAULT 'PRIVATE'
                               CHECK (age_visibility IN ('EVERYONE', 'CONNECTIONS', 'PRIVATE')),
    gender_visibility          VARCHAR(20) NOT NULL DEFAULT 'PRIVATE'
                               CHECK (gender_visibility IN ('EVERYONE', 'CONNECTIONS', 'PRIVATE')),
    online_status_visibility   VARCHAR(20) NOT NULL DEFAULT 'CONNECTIONS'
                               CHECK (online_status_visibility IN ('EVERYONE', 'CONNECTIONS', 'NOBODY')),
    last_seen_visibility       VARCHAR(20) NOT NULL DEFAULT 'CONNECTIONS'
                               CHECK (last_seen_visibility IN ('EVERYONE', 'CONNECTIONS', 'NOBODY')),
    connection_request_policy  VARCHAR(20) NOT NULL DEFAULT 'EVERYONE'
                               CHECK (connection_request_policy IN ('EVERYONE', 'CODE_ONLY', 'NOBODY')),
    call_policy                VARCHAR(20) NOT NULL DEFAULT 'CONNECTIONS'
                               CHECK (call_policy IN ('CONNECTIONS', 'NOBODY')),
    updated_at                 TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. user_sessions (refresh tokens stored exclusively as SHA-256 hashes)
CREATE TABLE user_sessions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    refresh_token_hash  VARCHAR(128) NOT NULL UNIQUE,
    device_name         VARCHAR(120),
    device_platform     VARCHAR(30),
    ip_hash             VARCHAR(128),
    revoked             BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at          TIMESTAMPTZ NOT NULL,
    last_used_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_user_sessions_user_active ON user_sessions (user_id, revoked, expires_at);

-- 6. connection_codes (unique human-readable code + opaque QR token, zero PII)
CREATE TABLE connection_codes (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code        VARCHAR(32) NOT NULL UNIQUE,
    qr_token    VARCHAR(128) NOT NULL UNIQUE,
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    rotated_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE UNIQUE INDEX ux_connection_codes_active_user ON connection_codes (user_id) WHERE active = TRUE;

-- 7. connection_requests
CREATE TABLE connection_requests (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sender_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    receiver_id   UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    source        VARCHAR(20) NOT NULL CHECK (source IN ('QR', 'CODE', 'USERNAME')),
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                  CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED')),
    note          VARCHAR(250),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    responded_at  TIMESTAMPTZ,
    CHECK (sender_id <> receiver_id)
);
-- Prevent duplicate pending requests in either direction
CREATE UNIQUE INDEX ux_connection_requests_pending_pair
    ON connection_requests (LEAST(sender_id, receiver_id), GREATEST(sender_id, receiver_id))
    WHERE status = 'PENDING';
CREATE INDEX idx_connection_requests_receiver ON connection_requests (receiver_id, status, created_at DESC);
CREATE INDEX idx_connection_requests_sender ON connection_requests (sender_id, status, created_at DESC);

-- 8. user_connections (canonical ordered pair prevents duplicate connections)
CREATE TABLE user_connections (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_a_id   UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_b_id   UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                CHECK (status IN ('ACTIVE', 'REMOVED')),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (user_a_id < user_b_id),
    CONSTRAINT uq_user_connections_pair UNIQUE (user_a_id, user_b_id)
);
CREATE INDEX idx_user_connections_a ON user_connections (user_a_id, status);
CREATE INDEX idx_user_connections_b ON user_connections (user_b_id, status);

-- 9. blocked_users
CREATE TABLE blocked_users (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    blocker_id  UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    blocked_id  UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason      VARCHAR(255),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (blocker_id <> blocked_id),
    CONSTRAINT uq_blocked_users_pair UNIQUE (blocker_id, blocked_id)
);
CREATE INDEX idx_blocked_users_blocked ON blocked_users (blocked_id);

-- 10. conversations
CREATE TABLE conversations (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type             VARCHAR(20) NOT NULL CHECK (type IN ('DIRECT', 'GROUP')),
    direct_key       VARCHAR(100) UNIQUE,
    last_message_at  TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_conversations_last_msg ON conversations (last_message_at DESC NULLS LAST);

-- 11. conversation_participants
CREATE TABLE conversation_participants (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id  UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    user_id          UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    is_muted         BOOLEAN NOT NULL DEFAULT FALSE,
    is_pinned        BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at       TIMESTAMPTZ,
    last_read_at     TIMESTAMPTZ,
    unread_count     INT NOT NULL DEFAULT 0,
    joined_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_conversation_participant UNIQUE (conversation_id, user_id)
);
CREATE INDEX idx_conv_participants_user ON conversation_participants (user_id, is_pinned DESC, deleted_at);

-- 12. groups
CREATE TABLE groups (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id    UUID NOT NULL UNIQUE REFERENCES conversations(id) ON DELETE CASCADE,
    name               VARCHAR(100) NOT NULL,
    description        VARCHAR(500),
    avatar_object_key  VARCHAR(255),
    created_by         UUID NOT NULL REFERENCES users(id),
    max_members        INT NOT NULL DEFAULT 256,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 13. group_members
CREATE TABLE group_members (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id    UUID NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role        VARCHAR(20) NOT NULL DEFAULT 'MEMBER'
                CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    joined_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_group_member UNIQUE (group_id, user_id)
);
CREATE INDEX idx_group_members_user ON group_members (user_id);

-- 14. messages (end-to-end encrypted payloads; server stores ciphertext only)
CREATE TABLE messages (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    client_message_id     UUID,
    conversation_id       UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_id             UUID NOT NULL REFERENCES users(id),
    type                  VARCHAR(20) NOT NULL
                          CHECK (type IN ('TEXT', 'IMAGE', 'VIDEO', 'DOCUMENT', 'VOICE', 'SYSTEM')),
    ciphertext            TEXT NOT NULL,
    nonce                 VARCHAR(128) NOT NULL,
    algorithm             VARCHAR(40) NOT NULL DEFAULT 'AES-256-GCM',
    sender_key_id         VARCHAR(100),
    reply_to_message_id   UUID REFERENCES messages(id) ON DELETE SET NULL,
    forwarded             BOOLEAN NOT NULL DEFAULT FALSE,
    edited                BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_for_everyone  BOOLEAN NOT NULL DEFAULT FALSE,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    edited_at             TIMESTAMPTZ,
    deleted_at            TIMESTAMPTZ
);
CREATE UNIQUE INDEX ux_messages_client_dedup
    ON messages (sender_id, client_message_id)
    WHERE client_message_id IS NOT NULL;
CREATE INDEX idx_messages_conversation_created ON messages (conversation_id, created_at DESC);
CREATE INDEX idx_messages_created_at ON messages (created_at DESC);

-- 15. message_attachments (encrypted blobs in object storage)
CREATE TABLE message_attachments (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id           UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    object_key           VARCHAR(255) NOT NULL,
    mime_type            VARCHAR(120) NOT NULL,
    file_size            BIGINT NOT NULL CHECK (file_size >= 0),
    file_name_encrypted  VARCHAR(512),
    sha256_checksum      VARCHAR(64) NOT NULL,
    duration_ms          INT,
    width                INT,
    height               INT,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_attachments_message ON message_attachments (message_id);

-- 16. message_receipts
CREATE TABLE message_receipts (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id    UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    user_id       UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status        VARCHAR(20) NOT NULL DEFAULT 'SENT'
                  CHECK (status IN ('SENT', 'DELIVERED', 'READ')),
    delivered_at  TIMESTAMPTZ,
    read_at       TIMESTAMPTZ,
    CONSTRAINT uq_message_receipt UNIQUE (message_id, user_id)
);
CREATE INDEX idx_receipts_user_status ON message_receipts (user_id, status);

-- 17. message_reactions
CREATE TABLE message_reactions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id  UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    emoji       VARCHAR(16) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_message_reaction UNIQUE (message_id, user_id, emoji)
);

-- 18. calls (metadata only; media flows via WebRTC P2P / future SFU)
CREATE TABLE calls (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id   UUID REFERENCES conversations(id) ON DELETE SET NULL,
    initiator_id      UUID NOT NULL REFERENCES users(id),
    call_type         VARCHAR(10) NOT NULL CHECK (call_type IN ('VOICE', 'VIDEO')),
    topology          VARCHAR(10) NOT NULL DEFAULT 'P2P' CHECK (topology IN ('P2P', 'SFU')),
    status            VARCHAR(20) NOT NULL DEFAULT 'RINGING'
                      CHECK (status IN ('RINGING', 'ACTIVE', 'ENDED', 'REJECTED', 'MISSED', 'FAILED')),
    started_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    answered_at       TIMESTAMPTZ,
    ended_at          TIMESTAMPTZ,
    duration_seconds  INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_calls_status_started ON calls (status, started_at DESC);
CREATE INDEX idx_calls_initiator ON calls (initiator_id, started_at DESC);

-- 19. call_participants
CREATE TABLE call_participants (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    call_id    UUID NOT NULL REFERENCES calls(id) ON DELETE CASCADE,
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status     VARCHAR(20) NOT NULL DEFAULT 'INVITED'
               CHECK (status IN ('INVITED', 'JOINED', 'DECLINED', 'MISSED', 'LEFT')),
    joined_at  TIMESTAMPTZ,
    left_at    TIMESTAMPTZ,
    CONSTRAINT uq_call_participant UNIQUE (call_id, user_id)
);
CREATE INDEX idx_call_participants_user ON call_participants (user_id, call_id);

-- 20. notifications
CREATE TABLE notifications (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type        VARCHAR(40) NOT NULL,
    title       VARCHAR(160) NOT NULL,
    body        VARCHAR(500) NOT NULL,
    metadata    JSONB NOT NULL DEFAULT '{}'::jsonb,
    is_read     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_notifications_user_read ON notifications (user_id, is_read, created_at DESC);

-- 21. user_reports
CREATE TABLE user_reports (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id          UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reported_user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason               VARCHAR(80) NOT NULL,
    details              TEXT,
    status               VARCHAR(20) NOT NULL DEFAULT 'OPEN'
                         CHECK (status IN ('OPEN', 'REVIEWING', 'RESOLVED', 'DISMISSED')),
    handled_by_admin_id  UUID,
    resolution_note      TEXT,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at          TIMESTAMPTZ,
    CHECK (reporter_id <> reported_user_id)
);
CREATE INDEX idx_reports_status ON user_reports (status, created_at DESC);
CREATE INDEX idx_reports_reported_user ON user_reports (reported_user_id);

-- 22. admin_users (separate from consumer users table)
CREATE TABLE admin_users (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username       VARCHAR(50) NOT NULL UNIQUE,
    full_name      VARCHAR(100) NOT NULL,
    password_hash  VARCHAR(255) NOT NULL,
    role           VARCHAR(30) NOT NULL DEFAULT 'MODERATOR'
                   CHECK (role IN ('SUPER_ADMIN', 'MODERATOR', 'ANALYST')),
    active         BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at  TIMESTAMPTZ,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 23. admin_audit_logs (immutable operational audit trail)
CREATE TABLE admin_audit_logs (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    admin_id     UUID NOT NULL REFERENCES admin_users(id),
    action       VARCHAR(80) NOT NULL,
    target_type  VARCHAR(50),
    target_id    UUID,
    metadata     JSONB NOT NULL DEFAULT '{}'::jsonb,
    ip_hash      VARCHAR(128),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_audit_logs_admin ON admin_audit_logs (admin_id, created_at DESC);
CREATE INDEX idx_audit_logs_created ON admin_audit_logs (created_at DESC);

-- Wire FK from user_reports.handled_by_admin_id -> admin_users.id
ALTER TABLE user_reports
    ADD CONSTRAINT fk_reports_admin
    FOREIGN KEY (handled_by_admin_id) REFERENCES admin_users(id) ON DELETE SET NULL;
