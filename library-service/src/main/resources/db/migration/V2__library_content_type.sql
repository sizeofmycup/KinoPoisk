ALTER TABLE library_entries RENAME COLUMN series_id TO content_id;

ALTER TABLE library_entries ADD COLUMN content_type VARCHAR(20) NOT NULL DEFAULT 'SERIES';

ALTER TABLE library_entries DROP COLUMN is_favorite;

ALTER TABLE library_entries DROP CONSTRAINT uk_user_series;

ALTER TABLE library_entries ADD CONSTRAINT uk_user_content UNIQUE (user_id, content_type, content_id);

DROP INDEX IF EXISTS idx_library_series;

CREATE INDEX idx_library_content ON library_entries (content_type, content_id);
