package com.kinopoisk.catalog.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "series")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Series {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "original_title", length = 200)
    private String originalTitle;

    @Column(length = 2000)
    private String description;

    @Column(name = "release_year")
    private Integer releaseYear;

    @Column(name = "end_year")
    private Integer endYear;

    @Column(length = 60)
    private String country;

    @Column(length = 40)
    private String status;

    @Column(name = "seasons_count")
    private Integer seasonsCount;

    @Column(name = "episodes_count")
    private Integer episodesCount;

    @Column(name = "episode_duration")
    private Integer episodeDuration;

    /** Имя файла загруженной обложки в каталоге приложения (null — обложка-заглушка). */
    @Column(name = "poster_file", length = 255)
    private String posterFile;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "series_genres", joinColumns = @JoinColumn(name = "series_id"))
    @Column(name = "genre", nullable = false, length = 40)
    @Builder.Default
    private Set<String> genres = new HashSet<>();
}
