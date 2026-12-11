package com.morality.backend.publication;

import com.morality.backend.experience.Experience;
import com.morality.backend.media.MediaAsset;
import com.morality.backend.publication.PublicationDtos.VersionInfo;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "published_story_versions", uniqueConstraints =
        @UniqueConstraint(name = "uk_story_version_number", columnNames = {"experience_id", "version_number"}))
public class PublishedStoryVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experience_id", nullable = false, foreignKey = @ForeignKey(name = "fk_story_version_experience"))
    private Experience experience;

    @Column(nullable = false)
    private int versionNumber;

    @Column(nullable = false)
    private Instant publishedAt;

    // Public projection is deliberately separate from the private snapshot.
    @Column(nullable = false, length = 160)
    private String title;
    @Column(length = 280)
    private String summary;
    @Column(length = 80)
    private String theme;
    private Integer estimatedMinutes;

    @Column(nullable = false, columnDefinition = "text")
    private String snapshot;

    @ManyToMany
    @Immutable
    @JoinTable(name = "published_story_media",
            joinColumns = @JoinColumn(name = "version_id", foreignKey = @ForeignKey(name = "fk_published_media_version")),
            inverseJoinColumns = @JoinColumn(name = "media_asset_id", foreignKey = @ForeignKey(name = "fk_published_media_asset")),
            indexes = @Index(name = "idx_published_media_asset", columnList = "media_asset_id"))
    private Set<MediaAsset> media;

    protected PublishedStoryVersion() { }

    PublishedStoryVersion(Experience experience, int versionNumber, String snapshot, Set<MediaAsset> media) {
        this.experience = experience;
        this.versionNumber = versionNumber;
        this.publishedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        this.title = experience.getTitle();
        this.summary = experience.getSummary();
        this.theme = experience.getTheme();
        this.estimatedMinutes = experience.getEstimatedMinutes();
        this.snapshot = snapshot;
        this.media = media;
    }

    VersionInfo info() {
        return new VersionInfo(id, versionNumber, publishedAt);
    }

    public UUID id() { return id; }
    public UUID experienceId() { return experience.getId(); }
    public int versionNumber() { return versionNumber; }
    public String title() { return title; }
    public String snapshot() { return snapshot; }
}
