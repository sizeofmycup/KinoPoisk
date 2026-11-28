package com.kinopoisk.library.repository;

import com.kinopoisk.library.domain.LibraryEntry;
import com.kinopoisk.library.domain.MediaType;
import com.kinopoisk.library.domain.WatchStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LibraryEntryRepository extends JpaRepository<LibraryEntry, Long> {

    Optional<LibraryEntry> findByUserIdAndContentTypeAndContentId(Long userId, MediaType contentType, Long contentId);

    Page<LibraryEntry> findByUserId(Long userId, Pageable pageable);

    Page<LibraryEntry> findByUserIdAndStatus(Long userId, WatchStatus status, Pageable pageable);

    boolean existsByUserIdAndContentTypeAndContentId(Long userId, MediaType contentType, Long contentId);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, WatchStatus status);
}
