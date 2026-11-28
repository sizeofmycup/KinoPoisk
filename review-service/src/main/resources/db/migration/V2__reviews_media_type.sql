ALTER TABLE reviews RENAME COLUMN series_id TO content_id;

ALTER TABLE reviews ADD COLUMN media_type VARCHAR(20) NOT NULL DEFAULT 'SERIES';

ALTER TABLE reviews DROP CONSTRAINT uk_user_series_review;

ALTER TABLE reviews ADD CONSTRAINT uk_user_content_review UNIQUE (user_id, media_type, content_id);

DROP INDEX IF EXISTS idx_reviews_series;

CREATE INDEX idx_reviews_content ON reviews (media_type, content_id);
