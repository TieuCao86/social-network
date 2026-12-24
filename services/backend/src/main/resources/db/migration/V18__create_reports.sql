-- Báo cáo vi phạm: mỗi người chỉ báo cáo 1 nội dung 1 lần
CREATE SCHEMA IF NOT EXISTS moderation;

CREATE TABLE IF NOT EXISTS moderation.reports (
                                                  id              UUID PRIMARY KEY,
                                                  reporter_id     UUID         NOT NULL,
                                                  target_type     VARCHAR(20)  NOT NULL,
                                                  target_id       UUID         NOT NULL,
                                                  target_owner_id UUID         NOT NULL,
                                                  reason          VARCHAR(30)  NOT NULL,
                                                  details         VARCHAR(500),
                                                  status          VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
                                                  handled_by      UUID,
                                                  handled_at      TIMESTAMPTZ,
                                                  created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
                                                  updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
                                                  CONSTRAINT uk_reports_reporter_target UNIQUE (reporter_id, target_type, target_id),
                                                  CONSTRAINT chk_reports_target_type CHECK (target_type IN ('POST', 'USER')),
                                                  CONSTRAINT chk_reports_status CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED'))
);

-- Admin xem báo cáo chờ xử lý, mới nhất trước
CREATE INDEX IF NOT EXISTS idx_reports_status_created ON moderation.reports (status, created_at DESC);

-- Đếm số báo cáo của 1 bài / 1 người
CREATE INDEX IF NOT EXISTS idx_reports_target ON moderation.reports (target_type, target_id);