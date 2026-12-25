-- Tin 24 giờ. Không đặt FK sang identity/media để giữ ranh giới module (giống V16, V19).
CREATE SCHEMA IF NOT EXISTS story;

CREATE TABLE IF NOT EXISTS story.stories (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    author_id   UUID NOT NULL,
    file_id     UUID,
    media_type  VARCHAR(10),
    caption     VARCHAR(250),
    background  VARCHAR(20),
    expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_stories_media_type CHECK (media_type IS NULL OR media_type IN ('IMAGE', 'VIDEO')),
    CONSTRAINT chk_stories_content CHECK (file_id IS NOT NULL OR caption IS NOT NULL)
);

CREATE INDEX IF NOT EXISTS idx_stories_author_expires ON story.stories (author_id, expires_at DESC);

CREATE TABLE IF NOT EXISTS story.story_views (
    story_id  UUID NOT NULL REFERENCES story.stories (id) ON DELETE CASCADE,
    viewer_id UUID NOT NULL,
    viewed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (story_id, viewer_id)
);
