-- ============================================================
-- Tách bảng theo module vào schema riêng:
--   identity     : user (users, user_profiles, user_settings)
--   social_graph : relationship (friendships, follows)
--   content      : post + comment
--   media        : file (files)
--   notify       : notification (notifications)
--
-- SET SCHEMA dời luôn index, constraint, FK nội bộ đi theo bảng.
-- Bảng lịch sử của Flyway (flyway_schema_history) vẫn ở schema public.
-- Từ migration sau: LUÔN ghi tên bảng kèm schema, ví dụ content.posts.
-- ============================================================

CREATE SCHEMA IF NOT EXISTS identity;
CREATE SCHEMA IF NOT EXISTS social_graph;
CREATE SCHEMA IF NOT EXISTS content;
CREATE SCHEMA IF NOT EXISTS media;
CREATE SCHEMA IF NOT EXISTS notify;

-- identity
ALTER TABLE users         SET SCHEMA identity;
ALTER TABLE user_profiles SET SCHEMA identity;
ALTER TABLE user_settings SET SCHEMA identity;

-- social_graph
ALTER TABLE friendships SET SCHEMA social_graph;
ALTER TABLE follows     SET SCHEMA social_graph;

-- content: post
ALTER TABLE posts                SET SCHEMA content;
ALTER TABLE post_media           SET SCHEMA content;
ALTER TABLE post_reactions       SET SCHEMA content;
ALTER TABLE media_reactions      SET SCHEMA content;
ALTER TABLE post_reaction_counts SET SCHEMA content;

-- content: comment
ALTER TABLE comments      SET SCHEMA content;
ALTER TABLE comment_media SET SCHEMA content;

-- media
ALTER TABLE files SET SCHEMA media;

-- notify
ALTER TABLE notifications SET SCHEMA notify;
