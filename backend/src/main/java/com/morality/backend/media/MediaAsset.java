package com.morality.backend.media;

import com.morality.backend.experience.Experience;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

/** Metadata only: uploaded bytes live in the configured persistent media directory. */
@Entity
@Immutable
@Table(name = "media_assets")
public class MediaAsset {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experience_id", nullable = false, updatable = false)
    private Experience experience;

    @Column(nullable = false, length = 160)
    private String originalFilename;

    @Column(nullable = false, unique = true, length = 50)
    private String storageKey;

    @Column(nullable = false, length = 32)
    private String contentType;

    @Column(nullable = false)
    private long size;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected MediaAsset() { }

    public MediaAsset(Experience experience, String originalFilename, String storageKey, String contentType, long size) {
        this.experience = experience;
        this.originalFilename = originalFilename;
        this.storageKey = storageKey;
        this.contentType = contentType;
        this.size = size;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Experience getExperience() { return experience; }
    public String getOriginalFilename() { return originalFilename; }
    String getStorageKey() { return storageKey; }
    public String getContentType() { return contentType; }
    public long getSize() { return size; }
    public Instant getCreatedAt() { return createdAt; }
}
