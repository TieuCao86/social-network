-- Tìm bài theo nội dung, gõ không dấu vẫn ra ("xin chao" khớp "Xin chào").
-- unaccent là extension "trusted" nên neondb_owner tạo được.
CREATE EXTENSION IF NOT EXISTS unaccent SCHEMA public;

-- unaccent() chỉ là STABLE, cột generated cần hàm IMMUTABLE nên bọc lại
-- (chỉ định rõ từ điển để kết quả không phụ thuộc search_path).
CREATE OR REPLACE FUNCTION content.f_unaccent(text)
    RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
AS $$ SELECT public.unaccent('public.unaccent'::regdictionary, $1) $$;

ALTER TABLE content.posts
    ADD COLUMN IF NOT EXISTS search_vector tsvector
        GENERATED ALWAYS AS (to_tsvector('simple', content.f_unaccent(coalesce(content, '')))) STORED;

CREATE INDEX IF NOT EXISTS idx_posts_search_vector ON content.posts USING GIN (search_vector);
