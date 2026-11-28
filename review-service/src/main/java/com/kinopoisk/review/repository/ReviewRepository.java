package com.kinopoisk.review.repository;

import com.kinopoisk.review.domain.MediaType;
import com.kinopoisk.review.domain.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    Optional<Review> findByUserIdAndMediaTypeAndContentId(Long userId, MediaType mediaType, Long contentId);

    Page<Review> findByMediaTypeAndContentId(MediaType mediaType, Long contentId, Pageable pageable);

    Page<Review> findByUserId(Long userId, Pageable pageable);

    boolean existsByUserIdAndMediaTypeAndContentId(Long userId, MediaType mediaType, Long contentId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.mediaType = :mediaType AND r.contentId = :contentId")
    Double averageRating(@Param("mediaType") MediaType mediaType, @Param("contentId") Long contentId);

    long countByMediaTypeAndContentId(MediaType mediaType, Long contentId);

    @Query("SELECT r.contentId, AVG(r.rating), COUNT(r) FROM Review r "
            + "WHERE r.mediaType = :mediaType AND r.contentId IN :contentIds GROUP BY r.contentId")
    List<Object[]> aggregateForContentIds(@Param("mediaType") MediaType mediaType,
                                          @Param("contentIds") List<Long> contentIds);
}
