-- Gom thông báo: "A và 3 người khác đã bày tỏ cảm xúc..."
ALTER TABLE notify.notifications
    ADD COLUMN IF NOT EXISTS actor_count INT NOT NULL DEFAULT 1;

-- Phân trang cursor (created_at, id)
CREATE INDEX IF NOT EXISTS idx_notifications_recipient_cursor
    ON notify.notifications (recipient_id, created_at DESC, id DESC);

-- Tìm nhóm chưa đọc để gom
CREATE INDEX IF NOT EXISTS idx_notifications_group_unread
    ON notify.notifications (recipient_id, type, reference_id)
    WHERE is_read = false;

-- Expo push token của từng thiết bị
CREATE TABLE IF NOT EXISTS notify.device_tokens (
                                                    id         UUID PRIMARY KEY,
                                                    user_id    UUID         NOT NULL,
                                                    token      VARCHAR(255) NOT NULL UNIQUE,
                                                    platform   VARCHAR(10)  NOT NULL,
                                                    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
                                                    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_device_tokens_user ON notify.device_tokens (user_id);