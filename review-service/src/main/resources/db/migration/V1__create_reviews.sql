CREATE TABLE reviews (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT        NOT NULL,
    series_id  BIGINT        NOT NULL,
    rating     INTEGER       NOT NULL CHECK (rating BETWEEN 1 AND 10),
    text       VARCHAR(2000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    updated_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_user_series_review UNIQUE (user_id, series_id)
);

CREATE INDEX idx_reviews_series ON reviews (series_id);
CREATE INDEX idx_reviews_user ON reviews (user_id);
