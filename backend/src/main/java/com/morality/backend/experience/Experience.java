package com.morality.backend.experience;

import com.morality.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "experiences")
public class Experience {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 10000)
    private String description;

    @Column(length = 280)
    private String summary;

    @Column(length = 80)
    private String theme;

    @Column(name = "estimated_minutes")
    private Integer estimatedMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @ColumnDefault("'DRAFT'")
    private ExperienceStatus status = ExperienceStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private User owner;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Experience() {
    }

    public Experience(String title, String description, User owner) {
        this.title = title;
        this.description = description;
        this.owner = owner;
    }

    public void updateDetails(String title, String description) {
        this.title = title;
        this.description = description;
    }

    /** Null added fields preserve legacy clients' metadata updates; unknown legacy values stay null. */
    public void updateMetadata(String summary, String theme, Integer estimatedMinutes) {
        if (summary != null) this.summary = summary;
        if (theme != null) this.theme = theme;
        if (estimatedMinutes != null) this.estimatedMinutes = estimatedMinutes;
    }

    public String getSummary() {
        return summary;
    }

    public String getTheme() {
        return theme;
    }

    public Integer getEstimatedMinutes() {
        return estimatedMinutes;
    }

    public void markPublished() {
        status = ExperienceStatus.PUBLISHED;
    }

    public ExperienceStatus getStatus() {
        return status;
    }

    @PrePersist
    void initializeTimestamps() {
        // PostgreSQL stores timestamps to microsecond precision; keep immediate and reloaded DTOs consistent.
        createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        updatedAt = createdAt;
    }

    @PreUpdate
    void updateTimestamp() {
        updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public User getOwner() {
        return owner;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
