CREATE TABLE series (
    id               BIGSERIAL PRIMARY KEY,
    title            VARCHAR(200) NOT NULL,
    original_title   VARCHAR(200),
    description      VARCHAR(2000),
    release_year     INTEGER,
    end_year         INTEGER,
    country          VARCHAR(60),
    status           VARCHAR(40),
    seasons_count    INTEGER,
    episodes_count   INTEGER,
    episode_duration INTEGER,
    poster_url       VARCHAR(500),
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE TABLE series_genres (
    series_id BIGINT      NOT NULL REFERENCES series (id) ON DELETE CASCADE,
    genre     VARCHAR(40) NOT NULL,
    PRIMARY KEY (series_id, genre)
);

CREATE INDEX idx_series_title ON series (title);
CREATE INDEX idx_series_release_year ON series (release_year);
CREATE INDEX idx_series_country ON series (country);
CREATE INDEX idx_series_status ON series (status);
CREATE INDEX idx_series_genres_genre ON series_genres (genre);
