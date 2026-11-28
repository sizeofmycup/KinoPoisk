package com.kinopoisk.catalog.repository;

import com.kinopoisk.catalog.domain.Movie;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MovieRepository extends JpaRepository<Movie, Long> {

    @Query("""
            SELECT DISTINCT m FROM Movie m
            LEFT JOIN m.genres g
            WHERE (:query IS NULL OR :query = ''
                   OR LOWER(m.title) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(COALESCE(m.originalTitle, '')) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(COALESCE(m.description, '')) LIKE LOWER(CONCAT('%', :query, '%')))
              AND (:genre IS NULL OR :genre = '' OR g = :genre)
              AND (:country IS NULL OR :country = '' OR m.country = :country)
              AND (:status IS NULL OR :status = '' OR m.status = :status)
              AND (:yearFrom IS NULL OR m.releaseYear >= :yearFrom)
              AND (:yearTo IS NULL OR m.releaseYear <= :yearTo)
            """)
    Page<Movie> search(@Param("query") String query,
                       @Param("genre") String genre,
                       @Param("country") String country,
                       @Param("status") String status,
                       @Param("yearFrom") Integer yearFrom,
                       @Param("yearTo") Integer yearTo,
                       Pageable pageable);

    @Query("SELECT DISTINCT g FROM Movie m JOIN m.genres g ORDER BY g")
    List<String> findAllGenres();

    @Query("SELECT DISTINCT m.country FROM Movie m WHERE m.country IS NOT NULL ORDER BY m.country")
    List<String> findAllCountries();

    @Query("SELECT DISTINCT m.status FROM Movie m WHERE m.status IS NOT NULL ORDER BY m.status")
    List<String> findAllStatuses();

    @Query("SELECT DISTINCT m.releaseYear FROM Movie m WHERE m.releaseYear IS NOT NULL ORDER BY m.releaseYear")
    List<Integer> findAllReleaseYears();
}
