package com.morality.backend.chapter;

import com.morality.backend.experience.Experience;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.UUID;

@Entity
@Table(name = "chapters", uniqueConstraints = @UniqueConstraint(
        name = "uk_chapter_experience_position", columnNames = {"experience_id", "chapter_position"}))
public class Chapter {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experience_id", nullable = false, updatable = false)
    private Experience experience;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 10000)
    private String description;

    @Column(name = "chapter_position", nullable = false)
    private int position;

    protected Chapter() {
    }

    public Chapter(Experience experience, String title, String description, int position) {
        this.experience = experience;
        updateDetails(title, description, position);
    }

    public void updateDetails(String title, String description, int position) {
        this.title = title;
        this.description = description;
        this.position = position;
    }

    /** Positions below zero are reserved for the first, uncommitted phase of a reorder. */
    void moveToPosition(int position) {
        this.position = position;
    }

    public UUID getId() {
        return id;
    }

    public Experience getExperience() {
        return experience;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public int getPosition() {
        return position;
    }
}
