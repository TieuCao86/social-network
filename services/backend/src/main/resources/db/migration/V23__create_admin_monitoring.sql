-- Trang quản trị: nhật ký thao tác + số liệu hiệu năng lưu lâu dài để truy vết.
-- Không đặt FK sang module khác (giống V16, V19, V22).
CREATE SCHEMA IF NOT EXISTS admin;

-- Ai làm gì, với cái gì, lúc nào. Giữ vĩnh viễn (ít dòng).
CREATE TABLE IF NOT EXISTS admin.audit_logs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id    UUID,
    action      VARCHAR(50)  NOT NULL,
    target_type VARCHAR(30),
    target_id   VARCHAR(64),
    detail      VARCHAR(1000),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_audit_logs_created ON admin.audit_logs (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_logs_target ON admin.audit_logs (target_type, target_id);

-- 1 dòng / phút. Giữ 30 ngày (~43.000 dòng, vài MB).
CREATE TABLE IF NOT EXISTS admin.metric_minutes (
    minute        TIMESTAMP WITH TIME ZONE PRIMARY KEY,
    requests      INT  NOT NULL DEFAULT 0,
    errors_4xx    INT  NOT NULL DEFAULT 0,
    errors_5xx    INT  NOT NULL DEFAULT 0,
    p50_ms        INT  NOT NULL DEFAULT 0,
    p95_ms        INT  NOT NULL DEFAULT 0,
    p99_ms        INT  NOT NULL DEFAULT 0,
    max_ms        INT  NOT NULL DEFAULT 0,
    heap_used_mb  INT  NOT NULL DEFAULT 0,
    heap_max_mb   INT  NOT NULL DEFAULT 0,
    non_heap_mb   INT  NOT NULL DEFAULT 0,
    threads       INT  NOT NULL DEFAULT 0,
    cpu_percent   REAL NOT NULL DEFAULT 0,
    db_active     INT  NOT NULL DEFAULT 0,
    db_idle       INT  NOT NULL DEFAULT 0,
    db_pending    INT  NOT NULL DEFAULT 0,
    ws_sessions   INT  NOT NULL DEFAULT 0,
    active_users  INT  NOT NULL DEFAULT 0
);

-- Thống kê từng endpoint theo giờ. Giữ 90 ngày.
CREATE TABLE IF NOT EXISTS admin.endpoint_hourly (
    hour      TIMESTAMP WITH TIME ZONE NOT NULL,
    method    VARCHAR(10)  NOT NULL,
    route     VARCHAR(200) NOT NULL,
    requests  INT    NOT NULL,
    errors    INT    NOT NULL,
    total_ms  BIGINT NOT NULL,
    max_ms    INT    NOT NULL,
    p95_ms    INT    NOT NULL,
    PRIMARY KEY (hour, method, route)
);

-- Từng request chậm hoặc lỗi 5xx (để truy vết). Giữ 30 ngày, tối đa vài trăm dòng/giờ.
CREATE TABLE IF NOT EXISTS admin.request_samples (
    id          BIGSERIAL PRIMARY KEY,
    at          TIMESTAMP WITH TIME ZONE NOT NULL,
    kind        VARCHAR(10)  NOT NULL,
    method      VARCHAR(10)  NOT NULL,
    route       VARCHAR(200) NOT NULL,
    path        VARCHAR(300) NOT NULL,
    status      INT NOT NULL,
    duration_ms INT NOT NULL,
    user_id     UUID,
    CONSTRAINT chk_request_samples_kind CHECK (kind IN ('SLOW', 'ERROR'))
);
CREATE INDEX IF NOT EXISTS idx_request_samples_at ON admin.request_samples (at DESC);

-- Người dùng có hoạt động theo ngày (giờ Việt Nam), để tính DAU/WAU/MAU. Giữ 400 ngày.
CREATE TABLE IF NOT EXISTS admin.user_activity (
    day     DATE NOT NULL,
    user_id UUID NOT NULL,
    PRIMARY KEY (day, user_id)
);
