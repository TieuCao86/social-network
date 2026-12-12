CREATE TABLE IF NOT EXISTS post_reaction_counts (
                                                    post_id        UUID        NOT NULL,
                                                    type           VARCHAR(20) NOT NULL,
                                                    reaction_count BIGINT      NOT NULL DEFAULT 0,

                                                    CONSTRAINT pk_post_reaction_counts PRIMARY KEY (post_id, type),
                                                    CONSTRAINT fk_post_reaction_counts_post
                                                        FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE,
                                                    CONSTRAINT chk_post_reaction_counts_type
                                                        CHECK (type IN ('LIKE', 'LOVE', 'HAHA', 'WOW', 'SAD', 'ANGRY')),
                                                    CONSTRAINT chk_post_reaction_counts_non_negative
                                                        CHECK (reaction_count >= 0)
);

-- Đồng bộ dữ liệu cũ từ post_reactions
INSERT INTO post_reaction_counts (post_id, type, reaction_count)
SELECT post_id, type, COUNT(*)
FROM post_reactions
GROUP BY post_id, type
ON CONFLICT (post_id, type) DO NOTHING;

-- Đồng bộ luôn tổng ở posts (có thể đang lệch do race condition cũ)
UPDATE posts p
SET reaction_count = COALESCE(
        (SELECT SUM(c.reaction_count)
         FROM post_reaction_counts c
         WHERE c.post_id = p.id), 0
                     )::BIGINT;