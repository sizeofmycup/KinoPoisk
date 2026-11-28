package com.kinopoisk.catalog.repository;

import com.kinopoisk.catalog.domain.Series;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SeriesRepository extends JpaRepository<Series, Long> {

    @Query("""
            SELECT DISTINCT s FROM Series s
            LEFT JOIN s.genres g
            WHERE (:query IS NULL OR :query = ''
                   OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(COALESCE(s.originalTitle, '')) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(COALESCE(s.description, '')) LIKE LOWER(CONCAT('%', :query, '%')))
              AND (:genre IS NULL OR :genre = '' OR g = :genre)
              AND (:country IS NULL OR :country = '' OR s.country = :country)
              AND (:status IS NULL OR :status = '' OR s.status = :status)
              AND (:yearFrom IS NULL OR s.releaseYear >= :yearFrom)
              AND (:yearTo IS NULL OR s.releaseYear <= :yearTo)
            """)
    Page<Series> search(@Param("query") String query,
                        @Param("genre") String genre,
                        @Param("country") String country,
                        @Param("status") String status,
                        @Param("yearFrom") Integer yearFrom,
                        @Param("yearTo") Integer yearTo,
                        Pageable pageable);

    @Query("SELECT DISTINCT g FROM Series s JOIN s.genres g ORDER BY g")
    List<String> findAllGenres();

    @Query("SELECT DISTINCT s.country FROM Series s WHERE s.country IS NOT NULL ORDER BY s.country")
    List<String> findAllCountries();

    @Query("SELECT DISTINCT s.status FROM Series s WHERE s.status IS NOT NULL ORDER BY s.status")
    List<String> findAllStatuses();

    @Query("SELECT DISTINCT s.releaseYear FROM Series s WHERE s.releaseYear IS NOT NULL ORDER BY s.releaseYear")
    List<Integer> findAllReleaseYears();
}
