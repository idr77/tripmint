-- Extend search_logs for US-F14 / US-T21 personal search history (H2 PostgreSQL mode + PostgreSQL 18)
ALTER TABLE search_logs ADD COLUMN user_id BIGINT REFERENCES users(id) ON DELETE CASCADE;
ALTER TABLE search_logs ADD COLUMN cabin_class VARCHAR(20) NOT NULL DEFAULT 'ECONOMY';
ALTER TABLE search_logs ADD COLUMN max_stops INTEGER;

CREATE INDEX idx_search_logs_user_created ON search_logs (user_id, created_at DESC);
