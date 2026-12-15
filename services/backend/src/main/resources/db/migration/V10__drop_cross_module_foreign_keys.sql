-- ============================================================
-- Bỏ khoá ngoại CHÉO module, chỉ giữ khoá ngoại NỘI BỘ module.
--
-- Mỗi module tự quản dữ liệu của mình; tham chiếu sang module khác
-- chỉ lưu id (UUID) và được kiểm tra ở tầng ứng dụng qua api/.
-- Việc dọn dữ liệu khi xoá user chuyển sang event UserDeleted
-- (trước đây dựa vào ON DELETE CASCADE từ bảng users).
--
-- FK nội bộ GIỮ LẠI:
--   user        : user_profiles -> users, user_settings -> users
--   post        : post_media -> posts, post_reactions -> posts,
--                 media_reactions -> post_media, post_reaction_counts -> posts
--   comment     : comments.parent_id -> comments, comment_media -> comments
-- ============================================================

-- post -> user
ALTER TABLE posts           DROP CONSTRAINT IF EXISTS fk_posts_author;
ALTER TABLE post_reactions  DROP CONSTRAINT IF EXISTS fk_post_reactions_user;
ALTER TABLE media_reactions DROP CONSTRAINT IF EXISTS fk_media_reactions_user;

-- relationship -> user
ALTER TABLE friendships DROP CONSTRAINT IF EXISTS fk_friendships_requester;
ALTER TABLE friendships DROP CONSTRAINT IF EXISTS fk_friendships_addressee;
ALTER TABLE follows     DROP CONSTRAINT IF EXISTS fk_follows_follower;
ALTER TABLE follows     DROP CONSTRAINT IF EXISTS fk_follows_following;

-- comment -> post, comment -> user
ALTER TABLE comments DROP CONSTRAINT IF EXISTS fk_comments_post;
ALTER TABLE comments DROP CONSTRAINT IF EXISTS fk_comments_user;

-- file -> user
ALTER TABLE files DROP CONSTRAINT IF EXISTS fk_files_uploaded_by;

-- notification -> user
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS fk_notifications_recipient;
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS fk_notifications_actor;

-- Index cho các cột sẽ được dùng khi dọn dữ liệu theo user (event UserDeleted)
-- mà chưa có index phù hợp.
CREATE INDEX IF NOT EXISTS idx_post_reactions_user  ON post_reactions (user_id);
CREATE INDEX IF NOT EXISTS idx_media_reactions_user ON media_reactions (user_id);
CREATE INDEX IF NOT EXISTS idx_notifications_actor  ON notifications (actor_id);
