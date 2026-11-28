CREATE TABLE movies (
    id               BIGSERIAL PRIMARY KEY,
    title            VARCHAR(200) NOT NULL,
    original_title   VARCHAR(200),
    description      VARCHAR(2000),
    release_year     INTEGER,
    country          VARCHAR(60),
    status           VARCHAR(40),
    duration_minutes INTEGER,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE TABLE movie_genres (
    movie_id BIGINT      NOT NULL REFERENCES movies (id) ON DELETE CASCADE,
    genre    VARCHAR(40) NOT NULL,
    PRIMARY KEY (movie_id, genre)
);

CREATE INDEX idx_movies_title ON movies (title);
CREATE INDEX idx_movies_release_year ON movies (release_year);
CREATE INDEX idx_movies_country ON movies (country);
CREATE INDEX idx_movies_status ON movies (status);
CREATE INDEX idx_movies_genres_genre ON movie_genres (genre);
