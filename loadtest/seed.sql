-- Tạo 2000 tài khoản test lt_00001..lt_02000, mật khẩu chung: LoadTest@2026
-- Mỗi người 3 bài công khai và theo dõi 20 người khác, để bảng tin có dữ liệu.
-- CHỈ chạy trên DB local/staging. Không chạy trên DB thật.
-- Chạy lại nhiều lần không sao (ON CONFLICT DO NOTHING).

INSERT INTO identity.users (id, username, email, password_hash, status, role, email_verified)
SELECT gen_random_uuid(),
       'lt_' || lpad(i::text, 5, '0'),
       'lt_' || lpad(i::text, 5, '0') || '@loadtest.local',
       '$2a$10$o3f1v02wiUWxxn6SL4AEE.kNgB7Xdn5KpYR1bYjQP8qjrbFzi/gP.',
       'ACTIVE', 'USER', TRUE
FROM generate_series(1, 2000) AS i
ON CONFLICT DO NOTHING;

INSERT INTO identity.user_profiles (user_id, full_name)
SELECT id, 'Load Test ' || substr(username, 4)
FROM identity.users WHERE username LIKE 'lt\_%'
ON CONFLICT DO NOTHING;

INSERT INTO identity.user_settings (user_id)
SELECT id FROM identity.users WHERE username LIKE 'lt\_%'
ON CONFLICT DO NOTHING;

-- 3 bài / người, rải trong 7 ngày gần đây
INSERT INTO content.posts (author_id, content, visibility, status, created_at, updated_at)
SELECT u.id,
       'Bài test số ' || n || ' của @' || u.username || '. Hôm nay trời đẹp, đi cà phê không mọi người?',
       'PUBLIC', 'ACTIVE',
       now() - (random() * interval '7 days'),
       now()
FROM identity.users u
CROSS JOIN generate_series(1, 3) AS n
WHERE u.username LIKE 'lt\_%'
  AND NOT EXISTS (SELECT 1 FROM content.posts p WHERE p.author_id = u.id);

-- Mỗi người theo dõi 20 người khác
WITH lt AS (
    SELECT id, row_number() OVER (ORDER BY username) - 1 AS rn, count(*) OVER () AS total
    FROM identity.users WHERE username LIKE 'lt\_%'
)
INSERT INTO social_graph.follows (follower_id, following_id)
SELECT a.id, b.id
FROM lt a
CROSS JOIN generate_series(1, 20) AS k
JOIN lt b ON b.rn = (a.rn + k * 37) % a.total
WHERE a.id <> b.id
ON CONFLICT DO NOTHING;

SELECT count(*) AS loadtest_users FROM identity.users WHERE username LIKE 'lt\_%';
