-- Extend search_logs for EPIC-F1 fixed-date flight searches (compatible H2 PostgreSQL mode and PostgreSQL 18)
ALTER TABLE search_logs ADD COLUMN departure_date DATE;
ALTER TABLE search_logs ADD COLUMN return_date DATE;
ALTER TABLE search_logs ADD COLUMN passengers INTEGER NOT NULL DEFAULT 1;
ALTER TABLE search_logs ADD COLUMN results_count INTEGER NOT NULL DEFAULT 0;
ALTER TABLE search_logs ADD COLUMN provider VARCHAR(32) NOT NULL DEFAULT 'stub';
