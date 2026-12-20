-- Bảng chặn riêng: chặn 1 chiều, 2 người có thể chặn nhau độc lập
CREATE TABLE IF NOT EXISTS social_graph.blocks (
                                                   blocker_id UUID NOT NULL,
                                                   blocked_id UUID NOT NULL,
                                                   created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
                                                   PRIMARY KEY (blocker_id, blocked_id),
                                                   CONSTRAINT chk_blocks_self CHECK (blocker_id <> blocked_id)
);

-- "Ai đang chặn tôi"
CREATE INDEX IF NOT EXISTS idx_blocks_blocked ON social_graph.blocks (blocked_id);

-- Chuyển dữ liệu chặn cũ từ friendships sang (requester = người chặn)
INSERT INTO social_graph.blocks (blocker_id, blocked_id, created_at)
SELECT requester_id, addressee_id, created_at
FROM social_graph.friendships
WHERE status = 'BLOCKED'
ON CONFLICT DO NOTHING;

DELETE FROM social_graph.friendships WHERE status = 'BLOCKED';

-- Cho truy vấn gợi ý bạn bè (bạn của bạn)
CREATE INDEX IF NOT EXISTS idx_friendships_requester_status ON social_graph.friendships (requester_id, status);
CREATE INDEX IF NOT EXISTS idx_friendships_addressee_status ON social_graph.friendships (addressee_id, status);