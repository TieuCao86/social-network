-- Trang cá nhân: WHERE author_id = ? ORDER BY created_at DESC, id DESC
CREATE INDEX IF NOT EXISTS idx_posts_author_cursor
    ON content.posts (author_id, created_at DESC, id DESC)
    WHERE status = 'ACTIVE';

-- Bảng tin: lọc theo nhiều tác giả rồi sắp theo thời gian
CREATE INDEX IF NOT EXISTS idx_posts_active_cursor
    ON content.posts (created_at DESC, id DESC)
    WHERE status = 'ACTIVE';

-- Feed cần "tôi đang follow ai"
CREATE INDEX IF NOT EXISTS idx_follows_follower
    ON social_graph.follows (follower_id);