CREATE TABLE library_entries (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    series_id       BIGINT       NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    current_season  INTEGER      NOT NULL DEFAULT 0,
    current_episode INTEGER      NOT NULL DEFAULT 0,
    is_favorite     BOOLEAN      NOT NULL DEFAULT FALSE,
    note            VARCHAR(1000),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    updated_at      TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_user_series UNIQUE (user_id, series_id)
);

CREATE INDEX idx_library_user ON library_entries (user_id);
CREATE INDEX idx_library_user_status ON library_entries (user_id, status);
CREATE INDEX idx_library_series ON library_entries (series_id);
