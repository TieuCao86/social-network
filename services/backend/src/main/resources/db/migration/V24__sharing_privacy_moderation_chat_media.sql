-- 1) Xác minh email: tài khoản tạo trước tính năng này coi như đã xác minh
UPDATE identity.users SET email_verified = TRUE WHERE email_verified = FALSE;

CREATE TABLE IF NOT EXISTS auth.email_verification_codes (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL,
    code_hash   VARCHAR(64) NOT NULL,
    attempts    INT NOT NULL DEFAULT 0,
    expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITH TIME ZONE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_email_verification_user ON auth.email_verification_codes (user_id, created_at DESC);

-- 2) Khoá tài khoản có thời hạn
ALTER TABLE identity.users
    ADD COLUMN IF NOT EXISTS banned_until TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS ban_reason   VARCHAR(500);

-- 3) Quyền riêng tư + thông báo
ALTER TABLE identity.user_settings
    ADD COLUMN IF NOT EXISTS message_privacy        VARCHAR(20) NOT NULL DEFAULT 'EVERYONE',
    ADD COLUMN IF NOT EXISTS searchable             BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS notify_reactions       BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS notify_comments        BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS notify_friend_requests BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS notify_followers       BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS notify_mentions        BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS notify_shares          BOOLEAN NOT NULL DEFAULT TRUE;

-- 4) Chia sẻ bài viết
ALTER TABLE content.posts
    ADD COLUMN IF NOT EXISTS shared_post_id UUID,
    ADD COLUMN IF NOT EXISTS share_count    BIGINT NOT NULL DEFAULT 0;
CREATE INDEX IF NOT EXISTS idx_posts_shared_post ON content.posts (shared_post_id) WHERE shared_post_id IS NOT NULL;

-- 5) Tin nhắn có ảnh, thu hồi tin nhắn
ALTER TABLE chat.messages ALTER COLUMN content DROP NOT NULL;
ALTER TABLE chat.messages
    ADD COLUMN IF NOT EXISTS file_id     UUID,
    ADD COLUMN IF NOT EXISTS recalled_at TIMESTAMP WITH TIME ZONE;
