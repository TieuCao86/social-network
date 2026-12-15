-- ============================================================
-- Event publication registry của Spring Modulith (bước đệm cho Outbox).
--
-- Khi publish event có @ApplicationModuleListener nghe, Modulith ghi 1 dòng
-- cho mỗi listener vào bảng này TRONG CÙNG transaction với dữ liệu nghiệp vụ.
-- Listener chạy xong -> completion_date được ghi.
-- completion_date IS NULL = event chưa xử lý xong (lỗi hoặc app tắt giữa chừng),
-- sẽ được gửi lại khi khởi động (republish-outstanding-events-on-restart).
--
-- Cấu trúc theo schema-postgresql.sql của spring-modulith-events-jdbc 1.2.
-- ============================================================

CREATE TABLE IF NOT EXISTS event_publication
(
    id               UUID                     NOT NULL,
    listener_id      TEXT                     NOT NULL,
    event_type       TEXT                     NOT NULL,
    serialized_event TEXT                     NOT NULL,
    publication_date TIMESTAMP WITH TIME ZONE NOT NULL,
    completion_date  TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS event_publication_serialized_event_hash_idx
    ON event_publication USING hash (serialized_event);

CREATE INDEX IF NOT EXISTS event_publication_by_completion_date_idx
    ON event_publication (completion_date);
