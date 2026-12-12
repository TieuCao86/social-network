-- Đồng bộ comment_count với dữ liệu thật.
-- Comment tạo trước khi có UPDATE comment_count ± 1 không được đếm,
-- nên bộ đếm ở posts có thể đang lệch. Cách đếm khớp với
-- CommentService.countComments: mọi comment ACTIVE (kể cả reply).
UPDATE posts p
SET comment_count = COALESCE(
        (SELECT COUNT(*)
         FROM comments c
         WHERE c.post_id = p.id
           AND c.status = 'ACTIVE'), 0
                    )::BIGINT;
