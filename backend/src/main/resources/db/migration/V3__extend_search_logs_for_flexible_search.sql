-- Extend search_logs for EPIC-F2 flexible-date searches and price analytics (H2 PostgreSQL mode + PostgreSQL 18)
ALTER TABLE search_logs ADD COLUMN search_mode VARCHAR(16) NOT NULL DEFAULT 'FIXED';
ALTER TABLE search_logs ADD COLUMN stay_duration_days INTEGER;
ALTER TABLE search_logs ADD COLUMN cheapest_price NUMERIC(10, 2);
