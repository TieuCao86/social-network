-- Xoá toàn bộ dữ liệu test (tài khoản lt_*). Các module không có FK chéo nhau,
-- nên phải xoá tay từng bảng có author_id / user_id của tài khoản test.
CREATE TEMP TABLE lt_ids AS SELECT id FROM identity.users WHERE username LIKE 'lt\_%';

CREATE TEMP TABLE lt_posts AS SELECT id FROM content.posts WHERE author_id IN (SELECT id FROM lt_ids);

DELETE FROM content.post_reactions   WHERE user_id IN (SELECT id FROM lt_ids) OR post_id IN (SELECT id FROM lt_posts);
DELETE FROM content.post_reaction_counts WHERE post_id IN (SELECT id FROM lt_posts);
DELETE FROM content.posts            WHERE author_id IN (SELECT id FROM lt_ids);
DELETE FROM social_graph.follows     WHERE follower_id IN (SELECT id FROM lt_ids) OR following_id IN (SELECT id FROM lt_ids);
DELETE FROM notify.notifications     WHERE recipient_id IN (SELECT id FROM lt_ids) OR actor_id IN (SELECT id FROM lt_ids);
-- Tin nhắn bị xoá theo (ON DELETE CASCADE)
DELETE FROM chat.conversations       WHERE user_a IN (SELECT id FROM lt_ids) OR user_b IN (SELECT id FROM lt_ids);
DELETE FROM auth.refresh_tokens      WHERE user_id   IN (SELECT id FROM lt_ids);
DELETE FROM identity.user_settings   WHERE user_id   IN (SELECT id FROM lt_ids);
DELETE FROM identity.user_profiles   WHERE user_id   IN (SELECT id FROM lt_ids);
DELETE FROM identity.users           WHERE id        IN (SELECT id FROM lt_ids);

DROP TABLE lt_posts;
DROP TABLE lt_ids;
