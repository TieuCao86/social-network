-- Nhắn tin 1-1. Nếu bên bạn đã có V19 thì đổi số cho file này (và 2 file sau) lên tiếp.
CREATE SCHEMA IF NOT EXISTS chat;
-- Không đặt FK sang identity.users: giữ ranh giới giữa các module (giống V16).

CREATE TABLE IF NOT EXISTS chat.conversations (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_a               UUID NOT NULL,
    user_b               UUID NOT NULL,
    last_message_at      TIMESTAMP WITH TIME ZONE,
    last_message_preview VARCHAR(200),
    last_sender_id       UUID,
    user_a_read_at       TIMESTAMP WITH TIME ZONE,
    user_b_read_at       TIMESTAMP WITH TIME ZONE,
    created_at           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- Java luôn xếp (user_a, user_b) theo UUID.compareTo trước khi lưu.
    -- Không dùng CHECK user_a < user_b vì Postgres so UUID khác cách Java so.
    CONSTRAINT uq_conversations_pair UNIQUE (user_a, user_b)
);

CREATE INDEX IF NOT EXISTS idx_conversations_a_last ON chat.conversations (user_a, last_message_at DESC);
CREATE INDEX IF NOT EXISTS idx_conversations_b_last ON chat.conversations (user_b, last_message_at DESC);

CREATE TABLE IF NOT EXISTS chat.messages (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES chat.conversations (id) ON DELETE CASCADE,
    sender_id       UUID NOT NULL,
    content         VARCHAR(2000) NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_messages_conv_created ON chat.messages (conversation_id, created_at DESC, id DESC);
